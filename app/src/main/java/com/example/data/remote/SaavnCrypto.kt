package com.example.data.remote

import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.DESKeySpec

object SaavnCrypto {
    private const val DES_KEY = "38346591"

    fun decryptMediaUrls(encryptedMediaUrl: String, has320Kbps: Boolean): Triple<String, String, String> {
        if (encryptedMediaUrl.isBlank()) return Triple("", "", "")
        return try {
            val keySpec = DESKeySpec(DES_KEY.toByteArray(Charsets.UTF_8))
            val keyFactory = SecretKeyFactory.getInstance("DES")
            val secretKey = keyFactory.generateSecret(keySpec)
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey)
            val decodedBytes = Base64.decode(encryptedMediaUrl, Base64.DEFAULT)
            var url = String(cipher.doFinal(decodedBytes), Charsets.UTF_8)
                .replace("http://", "https://")
                .trim()

            val url96 = when {
                url.contains("_320.") -> url.replace("_320.", "_96.")
                url.contains("_160.") -> url.replace("_160.", "_96.")
                else -> url
            }
            val url160 = when {
                url.contains("_96.") -> url.replace("_96.", "_160.")
                url.contains("_320.") -> url.replace("_320.", "_160.")
                else -> url
            }
            val url320 = if (has320Kbps) {
                when {
                    url.contains("_96.") -> url.replace("_96.", "_320.")
                    url.contains("_160.") -> url.replace("_160.", "_320.")
                    else -> url
                }
            } else {
                url160
            }
            Triple(url320, url160, url96)
        } catch (_: Exception) {
            Triple("", "", "")
        }
    }

    fun upgradeArtworkUrl(rawUrl: String): String {
        if (rawUrl.isBlank()) return ""
        return rawUrl
            .replace("http://", "https://")
            .replace("150x150", "500x500")
            .replace("50x50", "500x500")
            .trim()
    }

    fun cleanHtmlEntities(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }
}
