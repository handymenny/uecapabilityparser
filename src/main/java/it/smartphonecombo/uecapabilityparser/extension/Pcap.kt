package it.smartphonecombo.uecapabilityparser.extension

import it.smartphonecombo.uecapabilityparser.pcap.buffer.Buffer
import it.smartphonecombo.uecapabilityparser.pcap.packet.Packet
import it.smartphonecombo.uecapabilityparser.pcap.packet.sctp.SctpDataChunk
import it.smartphonecombo.uecapabilityparser.pcap.packet.upperpdu.PDUOption
import it.smartphonecombo.uecapabilityparser.pcap.packet.upperpdu.UpperPDUPacket
import it.smartphonecombo.uecapabilityparser.pcap.protocol.Protocol

/** [SctpDataChunk.getPayloadProtocolIdentifier] with a shorter name */
internal inline val SctpDataChunk.ppid
    get() = payloadProtocolIdentifier

internal fun UpperPDUPacket.getIPv4Dst(): String? {
    val tag = options.find { it.type == PDUOption.TagOption.IPV4_DST } ?: return null
    return ipv4BufferToStr(tag.value)
}

internal fun UpperPDUPacket.getIPv4Src(): String? {
    val tag = options.find { it.type == PDUOption.TagOption.IPV4_SRC } ?: return null
    return ipv4BufferToStr(tag.value)
}

private fun ipv4BufferToStr(buffer: Buffer): String {
    val a = buffer.getUnsignedByte(0)
    val b = buffer.getUnsignedByte(1)
    val c = buffer.getUnsignedByte(2)
    val d = buffer.getUnsignedByte(3)
    return "$a.$b.$c.$d"
}

internal operator fun Packet.contains(p: Protocol): Boolean = hasProtocol(p)
