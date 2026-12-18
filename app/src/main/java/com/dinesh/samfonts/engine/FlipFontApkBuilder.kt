package com.dinesh.samfonts.engine

import android.content.Context
import com.android.apksig.ApkSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.File
import java.io.FileOutputStream
import java.io.FilterOutputStream
import java.io.OutputStream
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BuiltFlipFontApk(
    val apkFile: File,
    val packageName: String,
    val slug: String
)

/**
 * Builds a valid, 4-byte-aligned, V1+V2+V3 signed Samsung FlipFont APK on-device
 * bundling both Regular and Bold .ttf files and Samsung's <font>/<sans>/<droidname> XML.
 */
object FlipFontApkBuilder {

    private const val PKG_PLACEHOLDER = "com.monotype.android.font.sf000000000000"
    private const val NAME_PLACEHOLDER = "SAMFONT_NAME_PLACEHOLDER_0000000"

    suspend fun buildSignedFlipFontApk(
        context: Context,
        regularFontFile: File,
        boldFontFile: File,
        displayName: String
    ): Result<BuiltFlipFontApk> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = displayName.trim().ifEmpty { "SamFonts Custom" }
            val slug = buildFixed12Slug(cleanName)
            val targetPkg = "com.monotype.android.font.sf$slug"
            val targetAppLabel = cleanName
                .replace(Regex("[^\\x20-\\x7E]"), "")
                .take(NAME_PLACEHOLDER.length)
                .ifEmpty { "SamFonts Custom" }
                .padEnd(NAME_PLACEHOLDER.length, ' ')

            val apkDir = File(context.cacheDir, "apks").apply { mkdirs() }
            val unsignedApk = File(apkDir, "samfont_${slug}_unsigned.apk")
            val signedApk = File(apkDir, "samfont_${slug}.apk")

            val templateEntries = LinkedHashMap<String, ByteArray>()
            context.assets.open("flipfont_template.apk").use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && !entry.name.startsWith("META-INF/")) {
                            val raw = zis.readBytes()
                            val patched = when (entry.name) {
                                "AndroidManifest.xml", "resources.arsc" -> {
                                    patchBytes(
                                        patchBytes(raw, PKG_PLACEHOLDER, targetPkg),
                                        NAME_PLACEHOLDER,
                                        targetAppLabel
                                    )
                                }
                                else -> raw
                            }
                            templateEntries[entry.name] = patched
                        }
                        entry = zis.nextEntry
                    }
                }
            }

            val regularAsset = "$slug.ttf"
            val boldAsset = "$slug-Bold.ttf"
            val escapedDisplayName = cleanName
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")

            val samsungFontXml = """
                <?xml version="1.0" encoding="utf-8"?>
                <font displayname="$escapedDisplayName">
                    <sans>
                        <file>
                            <filename>$regularAsset</filename>
                            <droidname>DroidSans.ttf</droidname>
                        </file>
                        <file>
                            <filename>$boldAsset</filename>
                            <droidname>DroidSans-Bold.ttf</droidname>
                        </file>
                    </sans>
                </font>
            """.trimIndent().toByteArray(StandardCharsets.UTF_8)

            templateEntries["assets/xml/$slug.xml"] = samsungFontXml
            templateEntries["assets/fonts/$regularAsset"] = regularFontFile.readBytes()
            templateEntries["assets/fonts/$boldAsset"] = boldFontFile.readBytes()

            writeAlignedZip(unsignedApk, templateEntries)
            signApkV2(unsignedApk, signedApk)
            unsignedApk.delete()

            BuiltFlipFontApk(apkFile = signedApk, packageName = targetPkg, slug = slug)
        }
    }

    private fun buildFixed12Slug(displayName: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(displayName.lowercase(Locale.US).toByteArray(StandardCharsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(Locale.US, it) }
        val prefix = displayName.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]"), "")
            .take(6)
        return (prefix + hex).take(12).padEnd(12, '0')
    }

    private fun patchBytes(source: ByteArray, find: String, replace: String): ByteArray {
        require(find.length == replace.length) { "Fixed-length patch mismatch" }
        var data = replaceSequence(
            source,
            find.toByteArray(StandardCharsets.UTF_8),
            replace.toByteArray(StandardCharsets.UTF_8)
        )
        data = replaceSequence(
            data,
            find.toByteArray(StandardCharsets.UTF_16LE),
            replace.toByteArray(StandardCharsets.UTF_16LE)
        )
        return data
    }

    private fun replaceSequence(data: ByteArray, pattern: ByteArray, replacement: ByteArray): ByteArray {
        if (pattern.isEmpty() || data.size < pattern.size) return data
        val out = data.copyOf()
        var i = 0
        while (i <= out.size - pattern.size) {
            var match = true
            for (j in pattern.indices) {
                if (out[i + j] != pattern[j]) {
                    match = false
                    break
                }
            }
            if (match) {
                System.arraycopy(replacement, 0, out, i, replacement.size)
                i += pattern.size
            } else {
                i++
            }
        }
        return out
    }

    private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }

    private fun writeAlignedZip(outFile: File, entries: Map<String, ByteArray>) {
        CountingOutputStream(FileOutputStream(outFile)).use { cos ->
            ZipOutputStream(cos).use { zos ->
                for ((name, bytes) in entries) {
                    val entry = ZipEntry(name)
                    entry.time = 0L
                    if (name == "resources.arsc") {
                        entry.method = ZipEntry.STORED
                        entry.size = bytes.size.toLong()
                        entry.compressedSize = bytes.size.toLong()
                        val crc = CRC32().apply { update(bytes) }
                        entry.crc = crc.value

                        zos.flush()
                        val nameLen = name.toByteArray(StandardCharsets.UTF_8).size
                        val dataOffset = cos.count + 30L + nameLen
                        val pad = ((4L - (dataOffset % 4L)) % 4L).toInt()
                        if (pad > 0) {
                            entry.extra = ByteArray(pad)
                        }
                    } else {
                        entry.method = ZipEntry.DEFLATED
                    }
                    zos.putNextEntry(entry)
                    zos.write(bytes)
                    zos.closeEntry()
                }
            }
        }
    }

    private fun signApkV2(inputApk: File, outputApk: File) {
        val (privateKey, cert) = generateEphemeralKeyAndCert()
        val signerConfig = ApkSigner.SignerConfig.Builder(
            "samfonts",
            privateKey,
            listOf(cert)
        ).build()

        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(inputApk)
            .setOutputApk(outputApk)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }

    private fun generateEphemeralKeyAndCert(): Pair<PrivateKey, X509Certificate> {
        val keyGen = KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048, SecureRandom())
        val keyPair = keyGen.generateKeyPair()

        val now = System.currentTimeMillis()
        val notBefore = Date(now - 86_400_000L)
        val notAfter = Date(now + 10L * 365L * 86_400_000L)
        val subject = X500Name("CN=SamFonts Studio, O=SamFonts, C=US")
        val serial = BigInteger(64, SecureRandom())

        val certBuilder = JcaX509v3CertificateBuilder(
            subject,
            serial,
            notBefore,
            notAfter,
            subject,
            keyPair.public
        )
        val signer = JcaContentSignerBuilder("SHA256WithRSA")
            .setProvider(BouncyCastleProvider())
            .build(keyPair.private)
        val cert = JcaX509CertificateConverter()
            .setProvider(BouncyCastleProvider())
            .getCertificate(certBuilder.build(signer))

        return keyPair.private to cert
    }
}
