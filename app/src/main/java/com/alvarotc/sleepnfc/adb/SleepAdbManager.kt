package com.alvarotc.sleepnfc.adb

import android.content.Context
import android.os.Build
import android.sun.security.x509.AlgorithmId
import android.sun.security.x509.CertificateAlgorithmId
import android.sun.security.x509.CertificateExtensions
import android.sun.security.x509.CertificateIssuerName
import android.sun.security.x509.CertificateSerialNumber
import android.sun.security.x509.CertificateSubjectName
import android.sun.security.x509.CertificateValidity
import android.sun.security.x509.CertificateVersion
import android.sun.security.x509.CertificateX509Key
import android.sun.security.x509.KeyIdentifier
import android.sun.security.x509.SubjectKeyIdentifierExtension
import android.sun.security.x509.X500Name
import android.sun.security.x509.X509CertImpl
import android.sun.security.x509.X509CertInfo
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import java.io.File
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * libadb connection manager with our own key. The RSA key and its certificate live in no-backup app-private
 * storage and are never logged. Never call close() on this: it destroys the private key (use disconnect()).
 */
class SleepAdbManager(context: Context) : AbsAdbConnectionManager() {
    private val dir = context.noBackupFilesDir
    private val key: PrivateKey
    private val cert: Certificate

    init {
        setApi(Build.VERSION.SDK_INT)
        setTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
        setThrowOnUnauthorised(true)
        val keyFile = File(dir, KEY_FILE)
        val certFile = File(dir, CERT_FILE)
        val loaded = runCatching {
            val k = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
            val c = certFile.inputStream().use { CertificateFactory.getInstance("X.509").generateCertificate(it) }
            k to c
        }.getOrNull()
        if (loaded != null) {
            key = loaded.first
            cert = loaded.second
        } else {
            val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048, SecureRandom()) }.generateKeyPair()
            key = pair.private
            cert = selfSigned(pair.public, pair.private)
            keyFile.writeBytes(key.encoded)
            certFile.writeBytes(cert.encoded)
        }
    }

    override fun getPrivateKey(): PrivateKey = key
    override fun getCertificate(): Certificate = cert
    override fun getDeviceName(): String = "SleepNFC"

    private fun selfSigned(pub: java.security.PublicKey, priv: PrivateKey): Certificate {
        val algorithm = "SHA512withRSA"
        val extensions = CertificateExtensions().apply {
            set("SubjectKeyIdentifier", SubjectKeyIdentifierExtension(KeyIdentifier(pub).identifier))
        }
        val name = X500Name("CN=SleepNFC")
        val notBefore = Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1))
        val notAfter = Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(365L * 30))
        val info = X509CertInfo().apply {
            set("version", CertificateVersion(2))
            set("serialNumber", CertificateSerialNumber(SecureRandom().nextInt() and Int.MAX_VALUE))
            set("algorithmID", CertificateAlgorithmId(AlgorithmId.get(algorithm)))
            set("subject", CertificateSubjectName(name))
            set("key", CertificateX509Key(pub))
            set("validity", CertificateValidity(notBefore, notAfter))
            set("issuer", CertificateIssuerName(name))
            set("extensions", extensions)
        }
        return X509CertImpl(info).also { it.sign(priv, algorithm) }
    }

    private companion object {
        const val KEY_FILE = "adb_key.pk8"
        const val CERT_FILE = "adb_cert.der"
        const val CONNECT_TIMEOUT_S = 10L
    }
}
