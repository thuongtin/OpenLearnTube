package org.openlearntube

/** [n] divided by [d], rounded half up, or up to the next whole unit when [up] is set. */
private fun divide(n:Long,d:Long,up:Boolean)=if(up) (n+d-1)/d else (n+d/2)/d

/**
 * A byte count in decimal units, as Android's storage settings and file managers show them, with the Vietnamese
 * decimal comma: whole kB below one megabyte, "4,7 MB" below ten, "48 MB" above. Every screen uses it, so a pack
 * keeps the same unit from the download offer to the Library. [roundUp] rounds an estimate up, so it never promises
 * less space than the file needs.
 */
internal fun byteSize(bytes:Long,roundUp:Boolean=false):String {
    val n=bytes.coerceAtLeast(0)
    val kb=divide(n,1_000,roundUp)
    if(kb<1_000) return "$kb kB"
    val tenths=divide(n,100_000,roundUp)
    if(tenths<100) return "${tenths/10},${tenths%10} MB"
    return "${divide(n,1_000_000,roundUp)} MB"
}
