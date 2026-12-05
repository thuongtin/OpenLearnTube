package org.openlearntube

import java.io.DataOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EbmlExtentTest {
    @get:Rule val folder=TemporaryFolder()

    private fun checkFile(write:DataOutputStream.()->Unit) {
        val f=folder.newFile()
        DataOutputStream(f.outputStream()).use(write)
        verifyContainerExtents(f)
    }

    private fun DataOutputStream.header() {
        writeInt(0x1a45dfa3); writeByte(0x80)
    }

    @Test fun acceptsKnownExtentWithPaddingAndUnknownExtent() {
        checkFile {
            header(); writeByte(0xec); writeByte(0x82); writeShort(0)
            writeInt(0x18538067); writeLong(0x0100000000000002); writeShort(0)
        }
        checkFile { header(); writeInt(0x18538067); writeLong(0x01ffffffffffffff); writeShort(0xec80) }
        checkFile { header(); writeInt(0x18538067); writeByte(0xff); writeShort(0xec80) }
        checkFile {
            header(); writeInt(0x18538067); writeByte(0xff)
            writeInt(0x1f43b675); writeByte(0xff) // Unknown-size Cluster: leave descendants to the extractor.
            writeByte(0xe7); writeByte(0x81); writeByte(0)
        }
    }

    @Test fun rejectsIncompleteDeclaredChildInsideUnknownSegment() {
        listOf<DataOutputStream.()->Unit>(
            { writeInt(0x1f43b675); writeByte(0x82); writeByte(0) },
            { writeInt(0x1f43b675) },
            { writeByte(0x1f); writeByte(0x43) }
        ).forEach { writeChild ->
            assertEquals("Tệp WebM chưa đủ dữ liệu.", assertThrows(IllegalStateException::class.java) {
                checkFile {
                    header(); writeInt(0x18538067); writeByte(0xff)
                    writeShort(0xec80)
                    writeChild()
                }
            }.message)
        }
    }

    @Test fun rejectsTruncatedKnownExtentAndInvalidHeader() {
        listOf<DataOutputStream.()->Unit>(
            { header(); writeInt(0x18538067); writeByte(0x82); writeByte(0) },
            { header(); writeInt(0x18538067); writeByte(0x40) },
            { header(); writeInt(0x18538067); writeByte(0) },
            { writeInt(0x1a45dfa3); writeByte(0x81) },
            { header(); writeByte(0xec); writeByte(0x80) },
            { header(); writeInt(0x18538067); writeLong(0x01fffffffffffffe) }
        ).forEach { fixture ->
            assertEquals("Tệp WebM chưa đủ dữ liệu.",
                assertThrows(IllegalStateException::class.java) { checkFile(fixture) }.message)
        }
    }
}
