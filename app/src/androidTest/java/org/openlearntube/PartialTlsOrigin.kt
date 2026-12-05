package org.openlearntube

import android.content.Context
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.security.KeyFactory
import java.security.KeyStore
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

/** Project-owned TLS origin, loopback only; test APK key is ephemeral. */
internal fun fixtureTlsServer(ctx:Context,port:Int=0):SSLServerSocket {
    val cert=ctx.resources.openRawResource(ctx.resources.getIdentifier("g4_origin","raw",ctx.packageName)).use {
        CertificateFactory.getInstance("X.509").generateCertificate(it)
    }
    val key=KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(File(ctx.cacheDir,"g4-tls-key.der").readBytes()))
    val keys=KeyStore.getInstance("PKCS12").apply {
        load(null,null);setKeyEntry("origin",key,CharArray(0),arrayOf(cert))
    }
    val km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply{init(keys,CharArray(0))}
    val tls=SSLContext.getInstance("TLS").apply {init(km.keyManagers,null,null)}
    return (tls.serverSocketFactory.createServerSocket() as SSLServerSocket).apply {
        reuseAddress=true;bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"),port),1)
    }
}

/** Real loopback TLS transport; never supplies an OkHttp interceptor, fake body or custom client trust manager. */
internal class PartialTlsOrigin(ctx: Context, val media: ByteArray, port: Int, val path:String="/audio.m4a") : Closeable {
    enum class Mode { CUT, CANCEL, FULL, HOLD_THEN_FULL, CHUNKED_PREFIX, CHUNKED_FULL }
    class Exchange(val mode: Mode) {
        val prefixSent=CountDownLatch(1)
        val cut=CountDownLatch(1)
        val done=CountDownLatch(1)
        @Volatile var peerClosed=false
    }
    companion object { const val PREFIX=8192 }
    private val plan=AtomicReference<Exchange?>(null)
    private val failure=AtomicReference<Throwable?>(null)
    val requests=AtomicInteger()
    private val server: SSLServerSocket
    private val worker: Thread
    @Volatile private var closed=false
    @Volatile private var active: SSLSocket?=null
    val boundPort get()=server.localPort
    val url get()="https://localhost:$boundPort$path"

    init {
        require(media.size>PREFIX)
        server=fixtureTlsServer(ctx,port)
        worker=thread(isDaemon=true,name="g4-private-tls-origin") {
            try { while(!closed) (server.accept() as SSLSocket).use { socket ->
                active=socket
                try { serve(socket) } finally { active=null }
            } } catch(e:Exception){ if(!closed)failure.compareAndSet(null,e) }
        }
    }
    fun expect(mode:Mode)=Exchange(mode).also { check(plan.compareAndSet(null,it)) }
    fun healthy(){failure.get()?.let{throw AssertionError("Origin failed",it)}}
    private fun serve(socket:SSLSocket){
        socket.soTimeout=12000
        val input=socket.inputStream.bufferedReader(Charsets.US_ASCII)
        check(input.readLine()=="GET $path HTTP/1.1")
        var header=input.readLine()
        while(!header.isNullOrEmpty()) header=input.readLine()
        val ex=checkNotNull(plan.getAndSet(null)){"Unexpected request"}
        requests.incrementAndGet()
        try{
            val out=socket.outputStream
            if(ex.mode==Mode.CHUNKED_PREFIX || ex.mode==Mode.CHUNKED_FULL) {
                val size=if(ex.mode==Mode.CHUNKED_PREFIX) PREFIX else media.size
                val type=if(path.endsWith(".webm")) "audio/webm" else "video/mp4"
                out.write("HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\nContent-Type: $type\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
                out.write("${size.toString(16)}\r\n".toByteArray(Charsets.US_ASCII))
                out.write(media,0,size)
                out.write("\r\n0\r\n\r\n".toByteArray(Charsets.US_ASCII));out.flush()
                ex.prefixSent.countDown()
                return
            }
            out.write("HTTP/1.1 200 OK\r\nContent-Length: ${media.size}\r\nContent-Type: audio/mp4\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
            out.write(media,0,PREFIX);out.flush();ex.prefixSent.countDown()
            when(ex.mode){
                Mode.CHUNKED_PREFIX, Mode.CHUNKED_FULL -> error("Chunked response already handled")
                Mode.CUT -> check(ex.cut.await(18,TimeUnit.SECONDS)) // leave socket scope, no remaining body
                Mode.CANCEL -> {
                    // No server cut here. Observe EOF/reset from the app, not the test timeout.
                    ex.peerClosed=try {input.read()==-1}
                        catch(e:SocketTimeoutException){ throw e }
                        catch(_:SocketException){true}
                }
                Mode.FULL, Mode.HOLD_THEN_FULL -> {
                    if(ex.mode==Mode.HOLD_THEN_FULL) check(ex.cut.await(18,TimeUnit.SECONDS))
                    out.write(media,PREFIX,media.size-PREFIX);out.flush()}
            }
        } finally {ex.done.countDown()}
    }
    override fun close(){closed=true;server.close();try{active?.close()}catch(_:IOException){};worker.join(1500)}
}
