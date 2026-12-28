package app.velthar.ai

import java.io.IOException
import java.net.URL
import java.net.URLConnection

/** The one door to the internet. Unit tests keep it shut: they once called the real server as hundreds of new players and spent its credit. */
object Net {
    private val shut get() = System.getProperty("velthar.offline") == "true"
    fun open(url: URL): URLConnection { if (shut && url.host !in HERE) throw IOException("no internet in unit tests: ${url.host}"); return url.openConnection() }
    private val HERE = setOf("localhost", "127.0.0.1", "[::1]", "")
}
