package org.openlearntube

import android.content.Context
import java.io.Closeable
import java.net.SocketException
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Loopback TLS test origin; Media3 must receive actual HTTP responses or time out. */
internal class PlayerFixtureOrigin(ctx: Context):Closeable {
    private val server=fixtureTlsServer(ctx)
    private val bytes=ctx.assets.open("sample/video.mp4").use{it.readBytes()}
    val url="https://localhost:${server.localPort}/video.mp4"
    val requests=AtomicInteger()
    @Volatile var mode=200
    @Volatile private var closed=false
    @Volatile private var failure:Throwable?=null
    private val worker=thread(isDaemon=true,name="f1-fixture"){
        try {while(!closed)server.accept().use { sock->
            sock.soTimeout=12000
            val input=sock.getInputStream().bufferedReader(Charsets.US_ASCII)
            check(input.readLine()=="GET /video.mp4 HTTP/1.1")
            var range=0;var header=input.readLine()
            while(!header.isNullOrEmpty()){
                if(header.startsWith("Range: bytes=",true))range=header.substringAfter('=').substringBefore('-').toInt()
                header=input.readLine()
            }
            requests.incrementAndGet()
            if(mode==-1){
                // Keep the connection open beyond Media3's read timeout; no synthetic exception.
                try { input.read() } catch(_:SocketTimeoutException){} catch(_:SocketException){}
            } else {
                val body=when(mode){200->bytes;0->ByteArray(4096){17};else->byteArrayOf()}
                val offset=range.coerceIn(0,body.size)
                val code=when{mode==0->200;mode==200 && offset>0->206;else->mode}
                val partial=if(code==206)"Content-Range: bytes $offset-${body.lastIndex}/${body.size}\r\n" else ""
                val backoff=if(code==429)"Retry-After: 120\r\n" else ""
                val out=sock.getOutputStream()
                out.write("HTTP/1.1 $code Fixture\r\nContent-Type: video/mp4\r\nContent-Length: ${body.size-offset}\r\n${partial}${backoff}Connection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                out.write(body,offset,body.size-offset);out.flush()
            }
        }} catch(e:Exception){if(!closed) failure=e}
    }
    fun healthy(){failure?.let{throw AssertionError("fixture failed",it)}}
    override fun close(){closed=true;server.close();worker.join(1500)}
}
