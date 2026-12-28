package app.velthar.ai

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.URL

class NetTest {
    @Test fun testsStayOffTheInternet() { assumeTrue(System.getProperty("velthar.liveAi") == null && System.getProperty("velthar.netTests") == null)
        assertTrue(runCatching { Net.open(URL(VeltharApi.BASE + "/health")) }.exceptionOrNull() is java.io.IOException); assertNotNull(Net.open(URL("http://127.0.0.1:9/"))) }
    /** Nobody opens a connection past the door. */
    @Test fun thereIsOnlyOneDoor() { val past = File("src/main/java").walk().filter { it.extension == "kt" && it.name != "Net.kt" }.filter { Regex("\\.(openConnection|openStream)\\(|OkHttpClient|\\bSocket\\(").containsMatchIn(it.readText()) }.map { it.name }.toList(); assertEquals(emptyList<String>(), past) }
}
