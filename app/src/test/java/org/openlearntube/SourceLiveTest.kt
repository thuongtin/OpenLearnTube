package org.openlearntube
import org.junit.*
class SourceLiveTest {
    @Test fun selectedBeforeMeasurement() {
        Assume.assumeTrue(System.getenv("OLT_LIVE") == "1")
        val errors = mutableListOf<String>()
        fun measure(key: String, action: () -> String) {
            try { println("LIVE $key: " + action()) }
            catch(e: Exception) { println("LIVE $key: " + e.javaClass.simpleName); errors += key }
        }
        measure("search: TED education") { YoutubeSource.search("TED education").size.also { check(it>0) }.toString() }
        for(id in listOf("jNQXAC9IVRw","eIho2S0ZahI","UF8uR6Z6KLc")) measure(id) {
            YoutubeSource.resolve(id).let { "streams=true en=" + (it.en?.lines?.size ?: 0) }
        }
        Assert.assertTrue(errors.toString(),errors.isEmpty())
    }
}
