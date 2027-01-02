package dev.airdevs.air2.core.server

import dev.airdevs.air2.core.model.ServerEntry
import dev.airdevs.air2.core.world.ServerPingParser
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.GZIPOutputStream

/** MC Java 版服务器列表探测（Server List Ping）。 */
object ServerPinger {
    fun ping(address: String, timeoutMs: Int = 3000): ServerEntry {
        val host = address.substringBefore(":").trim()
        val port = address.substringAfter(":", "").toIntOrNull() ?: 25565
        val start = System.currentTimeMillis()
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                socket.soTimeout = timeoutMs
                val out = DataOutputStream(socket.getOutputStream())
                val handshake = ByteArrayOutputStream()
                val h = DataOutputStream(handshake)
                writeVarInt(h, 0x00)
                writeVarInt(h, 760) // protocol version (1.19.1+)
                writeString(h, host)
                h.writeShort(port)
                writeVarInt(h, 1) // next state: status
                writeVarInt(out, handshake.size())
                out.write(handshake.toByteArray()); out.flush()
                // status request
                val req = ByteArrayOutputStream().also { it.write(byteArrayOf(0x01, 0x00)) } // length=1 packet id=0
                out.write(req.toByteArray()); out.flush()
                val input = DataInputStream(socket.getInputStream())
                readVarInt(input) // length
                readVarInt(input) // packet id
                val jsonLen = readVarInt(input)
                val jsonBytes = ByteArray(jsonLen)
                input.readFully(jsonBytes)
                val latency = System.currentTimeMillis() - start
                val parsed = ServerPingParser.parse(jsonBytes.decodeToString(), latency)
                ServerEntry(
                    name = parsed.motd.ifBlank { host },
                    address = address,
                    ping = if (parsed.online) "${parsed.latencyMs} ms" else "超时",
                    online = if (parsed.online) "${parsed.players}/${parsed.maxPlayers} 在线" else "不可达",
                    status = if (parsed.online) (if (parsed.latencyMs > 150) "warn" else "ok") else "bad",
                )
            }
        } catch (e: Exception) {
            ServerEntry(name = host, address = address, ping = "超时", online = "不可达", status = "bad")
        }
    }

    private fun writeVarInt(out: DataOutputStream, value: Int) {
        var v = value
        while (true) {
            if ((v and 0x7F.inv()) == 0) { out.write(v); return }
            out.write((v and 0x7F) or 0x80)
            v = v ushr 7
        }
    }

    private fun writeString(out: DataOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        writeVarInt(out, bytes.size); out.write(bytes)
    }

    private fun readVarInt(input: DataInputStream): Int {
        var result = 0; var shift = 0
        while (true) {
            val b = input.readUnsignedByte()
            result = result or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) return result
            shift += 7
            if (shift > 35) error("varint too big")
        }
    }
}

/** 将服务器列表写入游戏目录的 servers.dat（gzip NBT，最小字段 name/ip）。 */
object ServersDat {
    fun write(gameRoot: Path, servers: List<ServerEntry>) {
        runCatching {
            Files.createDirectories(gameRoot)
            val target = gameRoot.resolve("servers.dat")
            val tmp = gameRoot.resolve("servers.dat.tmp")
            GZIPOutputStream(Files.newOutputStream(tmp)).use { gz ->
                val out = DataOutputStream(gz)
                out.writeByte(10) // root TAG_Compound
                out.writeUTF("")
                out.writeByte(9) // TAG_List
                out.writeUTF("servers")
                out.writeByte(10) // element TAG_Compound
                out.writeInt(servers.size)
                for (s in servers) {
                    out.writeByte(8); out.writeUTF("name"); out.writeUTF(s.name)
                    out.writeByte(8); out.writeUTF("ip"); out.writeUTF(s.address)
                    out.writeByte(0) // end compound
                }
                out.writeByte(0) // end root
                out.flush()
            }
            runCatching { Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
                .onFailure { Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
        }
    }
}
