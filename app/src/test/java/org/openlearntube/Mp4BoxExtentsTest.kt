package org.openlearntube

import java.io.DataOutputStream
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Mp4BoxExtentsTest {
    @get:Rule val folder=TemporaryFolder()

    private fun checkFile(write:DataOutputStream.()->Unit) {
        val f=folder.newFile()
        DataOutputStream(f.outputStream()).use(write)
        verifyContainerExtents(f)
    }

    private fun DataOutputStream.box(size:Int,type:String) {
        writeInt(size)
        writeBytes(type)
    }

    @Test fun regularLargeAndToEndBoxes() {
        checkFile {
            box(8,"ftyp")
            box(1,"mdat");writeLong(17);writeByte(42)
            box(0,"free");writeByte(0)
        }
    }

    @Test fun rejectsTruncatedPayloadAndHeader() {
        assertThrows(IllegalStateException::class.java) {
            checkFile { box(8,"ftyp");box(42,"mdat");writeByte(42) }
        }
        assertThrows(IllegalStateException::class.java) {
            checkFile { box(8,"ftyp");box(1,"mdat");writeInt(0) }
        }
        assertThrows(IllegalStateException::class.java) {
            checkFile { box(8,"ftyp");box(1,"mdat");writeLong(-1) }
        }
        assertThrows(IllegalStateException::class.java) {
            checkFile { box(8,"ftyp");writeInt(0) }
        }
    }

    @Test fun otherContainersAreLeftToTheirExtractor() {
        checkFile { writeLong(0x4f67675300020000L);writeByte(1) }
    }
}
