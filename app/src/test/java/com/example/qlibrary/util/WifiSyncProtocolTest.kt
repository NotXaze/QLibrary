package com.example.qlibrary.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

class WifiSyncProtocolTest {

    @Test
    fun requestAndResponse_roundTripUtf8Content() {
        val sampleCsv = "\uFEFFtitle,authors,notes\r\n\"L'Étranger\",\"Albert Camus\",\"Chef-d'œuvre — résumé complet\"\r\n"

        val requestBytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                WifiSyncProtocol.writeRequest(out, sampleCsv)
            }
            baos.toByteArray()
        }

        val readReq = DataInputStream(ByteArrayInputStream(requestBytes)).use { input ->
            WifiSyncProtocol.readRequest(input)
        }
        assertEquals(sampleCsv, readReq)

        val responseBytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                WifiSyncProtocol.writeResponse(out, sampleCsv)
            }
            baos.toByteArray()
        }

        val readResp = DataInputStream(ByteArrayInputStream(responseBytes)).use { input ->
            WifiSyncProtocol.readResponse(input)
        }
        assertEquals(sampleCsv, readResp)
    }

    @Test(expected = IOException::class)
    fun readRequest_rejectsInvalidMagicHeader() {
        val bytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                out.writeUTF("BADMAGIC")
                out.writeInt(0)
            }
            baos.toByteArray()
        }

        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            WifiSyncProtocol.readRequest(input)
        }
    }

    @Test(expected = IOException::class)
    fun readResponse_rejectsErrorStatus() {
        val bytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                out.writeUTF("ERROR")
                out.writeInt(0)
            }
            baos.toByteArray()
        }

        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            WifiSyncProtocol.readResponse(input)
        }
    }

    @Test
    fun requestAndResponse_supportEmptyCsvPayload() {
        val bytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                WifiSyncProtocol.writeRequest(out, "")
            }
            baos.toByteArray()
        }
        val read = DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            WifiSyncProtocol.readRequest(input)
        }
        assertEquals("", read)
    }

    @Test(expected = IOException::class)
    fun readRequest_rejectsNegativePayloadLength() {
        val bytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                out.writeUTF(WifiSyncProtocol.MAGIC)
                out.writeInt(-1)
            }
            baos.toByteArray()
        }
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            WifiSyncProtocol.readRequest(input)
        }
    }

    @Test(expected = IOException::class)
    fun readRequest_rejectsOversizedPayloadLength() {
        val bytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                out.writeUTF(WifiSyncProtocol.MAGIC)
                out.writeInt(WifiSyncProtocol.MAX_PAYLOAD_BYTES + 1)
            }
            baos.toByteArray()
        }
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            WifiSyncProtocol.readRequest(input)
        }
    }

    @Test(expected = IOException::class)
    fun readRequest_failsOnTruncatedPayload() {
        val bytes = ByteArrayOutputStream().use { baos ->
            DataOutputStream(baos).use { out ->
                out.writeUTF(WifiSyncProtocol.MAGIC)
                out.writeInt(100)
                out.write(byteArrayOf(1, 2, 3))
            }
            baos.toByteArray()
        }
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            WifiSyncProtocol.readRequest(input)
        }
    }
}
