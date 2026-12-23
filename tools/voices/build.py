"""Pocket TTS (Kyutai, CC BY 4.0) -> ONNX files for an unmodified sherpa-onnx 2.x.
 * attention cache grows with the sentence instead of 1000 fixed slots
 * voices are ready-made caches inside encoder.onnx: `reference_audio` is one sample, the number of the voice
usage: build.py <language> <out dir> <voice> [voice ...]"""
import sys,os,json,math,numpy as np,torch,onnx
from onnx import helper as h,numpy_helper as nh,TensorProto as T
from pocket_tts import TTSModel
MS='com.microsoft'
class G:
    def __init__(s,up=None): s.n=[];s.i={};s.k=0;s.up=up
    def new(s,p='t'):
        r=s.up or s; r.k+=1; return f'{p}{r.k}'
    def c(s,v,d=None):
        a=np.asarray(v,d); r=s.up or s; key=(a.tobytes(),a.shape,str(a.dtype)) if a.size<9 else None
        if key and key in r.i: return r.i[key].name
        t=nh.from_array(np.ascontiguousarray(a).reshape(a.shape),r.new('c')); r.i[key or t.name]=t; return t.name
    def i64(s,*v): return s.c(list(v),'int64')
    def op(s,t,*a,o=1,out=None,dom='',**k):
        a=[s.c(x,'float32') if isinstance(x,float) else x for x in a]
        r=out or ([s.new() for _ in range(o)] if o>1 else [s.new()]); s.n.append(h.make_node(t,a,r,domain=dom,**k)); return r if len(r)>1 else r[0]
    def lin(s,x,w,b=None,q=True):
        w=w.detach().float().numpy().T
        if not q: y=s.op('MatMul',x,s.c(w,'float32')); return s.op('Add',y,s.c(b.detach().numpy(),'float32')) if b is not None else y
        sc=np.maximum(np.abs(w).max(0),1e-9)/127; W=np.clip(np.round(w/sc),-127,127).astype('int8')
        a=[x,s.c(W),s.c(sc,'float32'),s.c(np.zeros(len(sc),'int8'))]
        if b is not None: a.append(s.c(b.detach().float().numpy(),'float32'))
        return s.op('DynamicQuantizeMatMul',*a,dom=MS)
    def ln(s,x,m): return s.op('LayerNormalization',x,s.c(m.weight.detach().numpy(),'float32'),s.c(m.bias.detach().numpy(),'float32'),axis=-1,epsilon=float(m.eps))
    def dim(s,x,k): return s.op('Gather',s.op('Shape',x),s.i64(k),axis=0)
def save(g,name,ins,outs,path):
    m=h.make_model(h.make_graph(g.n,name,ins,outs,list(g.i.values())),opset_imports=[h.make_opsetid('',17),h.make_opsetid(MS,1)],ir_version=8)
    m.producer_name='velthar'; onnx.save(m,path)
V=h.make_tensor_value_info
def rope(period,D,n):
    f=np.exp(np.arange(D//2)*(-math.log(period)*2/D)); a=np.arange(n)[:,None]*f; return np.cos(a).astype('f'),np.sin(a).astype('f')
def turn(g,x,cs):  # x [1,H,S,D], pairs (r,i) interleaved
    c,s=cs; y=g.op('Reshape',x,g.i64(0,0,0,-1,2)); r,i=g.op('Split',y,g.i64(1,1),o=2,axis=-1)
    a=g.op('Sub',g.op('Mul',r,c),g.op('Mul',i,s)); b=g.op('Add',g.op('Mul',r,s),g.op('Mul',i,c)); return g.op('Reshape',g.op('Concat',a,b,axis=-1),g.i64(0,0,0,-1))
def layer(g,x,l,H,D,cs,mask,pk,pv,scale=False,keep=None,q=True):
    at=l.self_attn; p=g.lin(g.ln(x,l.norm1),at.in_proj.weight,q=q)
    p=g.op('Transpose',g.op('Reshape',p,g.i64(0,-1,3,H,D)),perm=[2,0,3,1,4]); Q,K,W=[g.op('Gather',p,g.c(k,'int64'),axis=0) for k in range(3)]
    Q,K=turn(g,Q,cs),turn(g,K,cs); K=g.op('Concat',pk,K,axis=2); W=g.op('Concat',pv,W,axis=2)
    a=g.op('Div',g.op('MatMul',Q,g.op('Transpose',K,perm=[0,1,3,2])),float(math.sqrt(D))); a=g.op('MatMul',g.op('Softmax',g.op('Add',a,mask),axis=-1),W)
    u=g.lin(g.op('Reshape',g.op('Transpose',a,perm=[0,2,1,3]),g.i64(0,-1,H*D)),at.out_proj.weight,q=q)
    if scale: u=g.op('Mul',u,g.c(l.layer_scale_1.scale.detach().numpy(),'float32'))
    x=g.op('Add',x,u); u=g.lin(g.op('FastGelu',g.lin(g.ln(x,l.norm2),l.linear1.weight,q=q),dom=MS),l.linear2.weight,q=q)
    if scale: u=g.op('Mul',u,g.c(l.layer_scale_2.scale.detach().numpy(),'float32'))
    if keep: K,W=[g.op('Slice',z,g.i64(-keep),g.i64(2**62),g.i64(2)) for z in (K,W)]
    return g.op('Add',x,u),K,W
def turns(g,tab,first,n):  # rows first..first+n as [1,1,n,D/2,1]
    e=g.op('Add',first,n); return [g.op('Unsqueeze',g.op('Slice',g.c(t),first,e,g.i64(0)),g.i64(0,1,4)) for t in tab]
def lm(f,out):
    t=f.transformer; L=len(t.layers); H=t.layers[0].self_attn.num_heads; D=t.layers[0].self_attn.dim_per_head
    top=G(); g=G(top); st=[f'past_{i}' for i in range(2*L)]; o=['conditioning','eos_logit']+[f'next_{i}' for i in range(2*L)]
    seq=g.op('Where',g.op('IsNaN','sequence'),g.c(f.bos_emb.detach().numpy(),'float32'),'sequence')
    x=g.op('Concat','text_embeddings',g.lin(seq,f.input_linear.weight,q=False),axis=1)
    n=g.dim(x,1); past=g.dim(st[0],2); at=g.op('Sub',past,g.i64(1)); cs=turns(g,rope(t.max_period,D,2048),at,n); tot=g.op('Add',past,n)
    # slot 0 is a dummy (sherpa starts dynamic dims at 1): always masked
    sq=g.i64(0); kpos=g.op('Range',g.c(0,'int64'),g.op('Squeeze',tot,sq),g.c(1,'int64')); qpos=g.op('Unsqueeze',g.op('Range',g.op('Squeeze',past,sq),g.op('Squeeze',tot,sq),g.c(1,'int64')),g.i64(1))
    ok=g.op('And',g.op('LessOrEqual',kpos,qpos),g.op('Greater',kpos,g.c(0,'int64'))); mask=g.op('Where',ok,0.0,-1e9)
    nx=[]
    for i,l in enumerate(t.layers): x,K,W=layer(g,x,l,H,D,cs,mask,st[2*i],st[2*i+1]); nx+=[K,W]
    x=g.op('Gather',g.ln(x,f.out_norm),g.c(-1,'int64'),axis=1); e=g.lin(x,f.out_eos.weight,f.out_eos.bias,q=False)
    F=T.FLOAT; r=[x,e]+nx; shp=[[1,'c'],[1,1]]+[[1,H,'m',D]]*(2*L)
    el=h.make_graph(g.n,'speak',[],[V(a,F,s) for a,s in zip(r,shp)])
    v=G(top); a=v.op('Reshape','text_embeddings',v.i64(2*L,1,H,-1,D)); rv=[v.op('Constant',value=nh.from_array(np.zeros((1,f.dim),'f'))),v.op('Constant',value=nh.from_array(np.zeros((1,1),'f')))]
    for i in range(2*L): rv.append(v.op('Concat',st[i],v.op('Gather',a,v.c(i,'int64'),axis=0),axis=2))
    th=h.make_graph(v.n,'ready_voice',[],[V(a,F,s) for a,s in zip(rv,shp)])
    top.op('If',top.op('Greater',top.op('Gather',top.op('Shape','text_embeddings'),top.c(1,'int64'),axis=0),top.c(1000,'int64')),out=o,then_branch=th,else_branch=el)
    save(top,'lm_main',[V('sequence',F,[1,'s',f.ldim]),V('text_embeddings',F,[1,'t',f.dim])]+[V(s,F,[1,H,'past',D]) for s in st],[V(a,F,s) for a,s in zip(o,[[1,f.dim],[1,1]]+[[1,H,'total',D]]*(2*L))],out+'/lm_main.int8.onnx')
def flow(f,out):
    n=f.flow_net; g=G(); lin=lambda x,m:g.lin(x,m.weight,m.bias); silu=lambda x:g.op('Mul',x,g.op('Sigmoid',x))
    def emb(m,t):
        a=g.op('Mul',t,g.c(m.freqs.numpy(),'float32')); x=g.op('Concat',g.op('Cos',a),g.op('Sin',a),axis=-1); x=lin(silu(g.lin(x,m.mlp[0].weight,m.mlp[0].bias)),m.mlp[2])
        d=g.op('Sub',x,g.op('ReduceMean',x,axes=[-1])); var=g.op('Div',g.op('ReduceSum',g.op('Mul',d,d),g.i64(-1)),float(m.mlp[0].out_features-1))
        return g.op('Div',g.op('Mul',x,g.c(m.mlp[3].alpha.detach().numpy(),'float32')),g.op('Sqrt',g.op('Add',var,float(m.mlp[3].eps))))
    y=g.op('Add',lin('c',n.cond_embed),g.op('Mul',g.op('Add',emb(n.time_embed[0],'s'),emb(n.time_embed[1],'t')),.5)); x=lin('x',n.input_proj); sy=silu(y); C=n.model_channels
    mod=lambda x,sh,sc:g.op('Add',g.op('Mul',x,g.op('Add',sc,1.0)),sh)
    for b in n.res_blocks:
        sh,sc,ga=g.op('Split',lin(sy,b.adaLN_modulation[1]),g.i64(C,C,C),o=3,axis=-1); z=lin(silu(lin(mod(g.ln(x,b.in_ln),sh,sc),b.mlp[0])),b.mlp[2]); x=g.op('Add',x,g.op('Mul',ga,z))
    sh,sc=g.op('Split',lin(sy,n.final_layer.adaLN_modulation[1]),g.i64(C,C),o=2,axis=-1)
    x=g.op('LayerNormalization',x,g.c(np.ones(C),'float32'),g.c(np.zeros(C),'float32'),axis=-1,epsilon=1e-6); x=g.lin(mod(x,sh,sc),n.final_layer.linear.weight,n.final_layer.linear.bias,q=False)
    g.op('Identity',x,out=['flow_dir']); F=T.FLOAT
    save(g,'lm_flow',[V('c',F,[1,f.dim]),V('s',F,[1,1]),V('t',F,[1,1]),V('x',F,[1,f.ldim])],[V('flow_dir',F,[1,f.ldim])],out+'/lm_flow.int8.onnx')
def decoder(m,out):
    f,mi=m.flow_lm,m.mimi; g=G(); ins=[];outs=[]; F=T.FLOAT
    def state(shape,ty=F): n=f'state_{len(ins)}'; ins.append(V(n,ty,shape)); return n
    def put(x,shape,ty=F): n=f'next_{len(outs)}'; g.op('Identity',x,out=[n]); outs.append(V(n,ty,shape))
    np_=lambda w:g.c(w.detach().float().numpy(),'float32')
    def conv(x,c):
        c=c.conv; P=(c.kernel_size[0]-1)*c.dilation[0]+1-c.stride[0]
        if P: s=state([1,c.in_channels,P]); x=g.op('Concat',s,x,axis=2); put(g.op('Slice',x,g.i64(-P),g.i64(2**62),g.i64(2)),[1,c.in_channels,P])
        return g.op('Conv',x,np_(c.weight),*([np_(c.bias)] if c.bias is not None else []),strides=list(c.stride),dilations=list(c.dilation),group=c.groups,kernel_shape=list(c.kernel_size))
    def convtr(x,c):
        c=c.convtr; S=c.stride[0]; P=c.kernel_size[0]-S; assert P==S; s=state([1,c.out_channels,P])
        y=g.op('ConvTranspose',x,np_(c.weight),strides=[S],group=c.groups,kernel_shape=list(c.kernel_size)); E=g.i64(2**62)  # bias added once, after the overlap
        a=g.op('Add',g.op('Slice',y,g.i64(0),g.i64(P),g.i64(2)),s); b=g.op('Slice',y,g.i64(P),g.i64(-P),g.i64(2)); put(g.op('Slice',y,g.i64(-P),E,g.i64(2)),[1,c.out_channels,P])
        y=g.op('Concat',a,b,axis=2); return g.op('Add',y,g.c(c.bias.detach().numpy()[None,:,None],'float32')) if c.bias is not None else y
    x=g.op('Add',g.op('Mul','latent',np_(f.emb_std)),np_(f.emb_mean)); x=g.op('Conv',g.op('Transpose',x,perm=[0,2,1]),np_(mi.quantizer.output_proj.weight),kernel_shape=[1])
    x=g.op('Transpose',convtr(x,mi.upsample.convtr),perm=[0,2,1])
    t=mi.decoder_transformer.transformer; C=t.context; H=t.layers[0].self_attn.num_heads; D=t.layers[0].self_attn.dim_per_head; assert mi.decoder_transformer.input_proj is None
    cnt=state([1],T.INT64); n=g.dim(x,1); put(g.op('Add',cnt,n),[1],T.INT64); cs=turns(g,rope(t.max_period,D,8192),cnt,n)
    z=g.i64(0); R=lambda a,b:g.op('Range',g.op('Squeeze',a,z),g.op('Squeeze',b,z),g.c(1,'int64')); end=g.op('Add',cnt,n)
    pk=R(g.op('Sub',cnt,g.i64(C)),end); pq=g.op('Unsqueeze',R(cnt,end),g.i64(1)); dl=g.op('Sub',pq,pk)
    mask=g.op('Where',g.op('And',g.op('And',g.op('GreaterOrEqual',dl,g.c(0,'int64')),g.op('Less',dl,g.c(C,'int64'))),g.op('GreaterOrEqual',pk,g.c(0,'int64'))),0.0,-1e9)
    for l in t.layers:
        a,b=state([1,H,C,D]),state([1,H,C,D]); x,K,W=layer(g,x,l,H,D,cs,mask,a,b,scale=True,keep=C,q=False); put(K,[1,H,C,D]); put(W,[1,H,C,D])
    x=g.op('Transpose',x,perm=[0,2,1])
    for l in mi.decoder.model:
        k=type(l).__name__
        if k=='ELU': x=g.op('Elu',x)
        elif k=='StreamingConvTranspose1d': x=convtr(x,l)
        elif k=='StreamingConv1d': x=conv(x,l)
        else:
            y=x
            for b in l.block: y=g.op('Elu',y) if type(b).__name__=='ELU' else conv(y,b)
            x=g.op('Add',x,y)
    r=m.config.mimi.sample_rate//200; fade=np.linspace(0,1,r,dtype='f')[None,None]  # a fresh decoder clicks: fade the first 5 ms in
    w=g.op('Where',g.op('Equal',cnt,g.i64(0)),g.c(fade),g.c(np.ones_like(fade))); a=g.op('Mul',g.op('Slice',x,g.i64(0),g.i64(r),g.i64(2)),w)
    g.op('Concat',a,g.op('Slice',x,g.i64(r),g.i64(2**62),g.i64(2)),out=['audio'],axis=2)
    save(g,'decoder',[V('latent',F,[1,'n',f.ldim])]+ins,[V('audio',F,[1,1,'samples'])]+outs,out+'/decoder.int8.onnx')
def rest(m,out):
    g=G(); w=m.flow_lm.conditioner.embed.weight.detach().float().numpy(); sc=np.abs(w).max(1,keepdims=True)/127; q=np.round(w/np.maximum(sc,1e-9)).astype('int8')
    a=g.op('Cast',g.op('Gather',g.c(q),'token_ids',axis=0),to=T.FLOAT); g.op('Mul',a,g.op('Gather',g.c(sc,'float32'),'token_ids',axis=0),out=['embeddings'])
    save(g,'text',[V('token_ids',T.INT64,[1,'n'])],[V('embeddings',T.FLOAT,[1,'n',w.shape[1]])],out+'/text_conditioner.onnx')
def voices(m,names,out):
    """All voices in encoder.onnx as int8 caches; the first sample of `audio` is the number of the voice."""
    A=[cache(m,n) for n in names]; L2,H,_,D=A[0].shape; g=G(); W=[];S=[]
    for a in A: sc=np.maximum(np.abs(a).max(2,keepdims=True),1e-9)/127; W.append(np.round(a/sc).astype('int8')); S.append(sc)
    at=np.cumsum([0]+[a.shape[2] for a in A]).astype('int64'); k=g.op('Cast',g.op('Round',g.op('Reshape',g.op('Slice','audio',g.i64(0),g.i64(1),g.i64(2)),g.i64(1))),to=T.INT64)
    t=g.c(at); w=g.op('Slice',g.c(np.concatenate(W,2)),g.op('Gather',t,k,axis=0),g.op('Gather',t,g.op('Add',k,g.i64(1)),axis=0),g.i64(2))
    y=g.op('Mul',g.op('Cast',w,to=T.FLOAT),g.op('Squeeze',g.op('Gather',g.c(np.stack(S),'float32'),k,axis=0),g.i64(0))); d=m.flow_lm.dim
    g.op('Reshape',y,g.i64(1,-1,d),out=['latents']); save(g,'voices',[V('audio',T.FLOAT,[1,1,'n'])],[V('latents',T.FLOAT,[1,'t',d])],out+'/encoder.onnx')
def cache(m,name):
    s=m.get_state_for_audio_prompt(name); o=[]
    for i in range(len(m.flow_lm.transformer.layers)):
        d=s[f'transformer.layers.{i}.self_attn']; k=d['cache'][:,0,:int(d['offset'][0])]; o+=[k[0],k[1]]
    a=torch.stack(o).permute(0,2,1,3).float().numpy(); assert np.isfinite(a).all(); return a
if __name__=='__main__':
    L,out,*vs=sys.argv[1:]; os.makedirs(out,exist_ok=True); m=TTSModel.load_model(language=L)
    with torch.no_grad(): lm(m.flow_lm,out); flow(m.flow_lm,out); decoder(m,out); rest(m,out); voices(m,vs,out)
    from pocket_tts.utils.utils import download_if_necessary; import pocket_tts
    cf=open(os.path.dirname(pocket_tts.__file__)+f'/config/{L}.yaml').read(); tk=json.load(open(download_if_necessary([w for w in cf.split() if 'tokenizer' in w and 'hf://' in w][0].strip('"'))))
    v=tk['model']['vocab']; json.dump({p:i for i,(p,_) in enumerate(v)},open(out+'/vocab.json','w'),ensure_ascii=False); json.dump({p:s for p,s in v},open(out+'/token_scores.json','w'),ensure_ascii=False); print('tokens',len(v),tk['model']['type'])
    print({f:round(os.path.getsize(out+'/'+f)/1e6,1) for f in sorted(os.listdir(out))})
