# Security

Found a way to read other players' data, to get at the server or to use up its credit? Please don't describe it in a public issue.

- Use **Report a vulnerability** under the repository's *Security* tab, if it is offered there.
- Otherwise open an issue that only says you found something, without details, and you will be told where to send them.

Please test against a server of your own (`cd server && npm test` starts one with fake AI providers), not against the live one.

Keys and passwords live only in the server's `.env` and in the repository's Actions secrets. None of them belongs in a commit.
