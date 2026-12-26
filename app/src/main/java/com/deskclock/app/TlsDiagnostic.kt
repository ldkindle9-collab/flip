package com.deskclock.app

import android.content.Context
import android.os.Build
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.security.Security
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket

/** Diagnóstico TLS somente leitura: não altera a conexão do clima. */
object TlsDiagnostic {
    fun run(context: Context): String {
        val out = StringBuilder()
        out.appendLine("FLIP Legacy — Diagnóstico TLS")
        out.appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        out.appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}")
        out.appendLine(
            "Data/hora do aparelho: " +
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
        )
        // Inicializa a pilha do clima (instala o Conscrypt em API antiga)
        // antes de listar os provedores, para o relatório refletir o uso real.
        try {
            SecureTls.socketFactory(context)
        } catch (e: Exception) {
            out.appendLine("Inicialização TLS do clima falhou: ${e.message}")
        }
        out.appendLine("Pilha TLS do clima: ${SecureTls.describe()}")
        out.appendLine("Provedores de segurança:")
        for (provider in Security.getProviders()) {
            out.appendLine("  ${provider.name} ${provider.version}")
        }
        out.appendLine()
        testEndpoint(context, "api.open-meteo.com", out)
        out.appendLine()
        testEndpoint(context, "geocoding-api.open-meteo.com", out)
        return out.toString()
    }

    private fun testEndpoint(context: Context, host: String, out: StringBuilder) {
        out.appendLine("== $host ==")
        try {
            val addresses = InetAddress.getAllByName(host)
            out.appendLine("DNS: OK " + addresses.joinToString { it.hostAddress })
        } catch (e: Exception) {
            out.appendLine("DNS: FALHOU")
            appendException(out, e)
            return
        }
        var tcpSocket: Socket? = null
        try {
            tcpSocket = Socket()
            tcpSocket.connect(InetSocketAddress(host, 443), 10000)
            out.appendLine("TCP 443: OK (${tcpSocket.remoteSocketAddress})")
        } catch (e: Exception) {
            out.appendLine("TCP 443: FALHOU")
            appendException(out, e)
            return
        } finally {
            try {
                tcpSocket?.close()
            } catch (e: Exception) {
                // fechamento do diagnóstico
            }
        }
        var sslSocket: SSLSocket? = null
        try {
            val factory = SecureTls.socketFactory(context)
            val plain = Socket()
            plain.connect(InetSocketAddress(host, 443), 10000)
            sslSocket = factory.createSocket(plain, host, 443, true) as SSLSocket
            out.appendLine(
                "Protocolos suportados: " +
                    sslSocket.supportedProtocols.joinToString(", ")
            )
            out.appendLine(
                "Protocolos habilitados: " +
                    sslSocket.enabledProtocols.joinToString(", ")
            )
            out.appendLine(
                "Ciphers habilitadas (${sslSocket.enabledCipherSuites.size}): " +
                    sslSocket.enabledCipherSuites.joinToString(", ")
            )
            sslSocket.soTimeout = 12000
            sslSocket.startHandshake()
            val session = sslSocket.session
            out.appendLine("Handshake: OK")
            out.appendLine("Protocolo negociado: ${session.protocol}")
            out.appendLine("Cipher negociada: ${session.cipherSuite}")
            val certs = session.peerCertificates
            out.appendLine("Certificados recebidos: ${certs.size}")
            for (cert in certs) {
                if (cert is X509Certificate) {
                    out.appendLine("  Assunto: ${cert.subjectDN.name}")
                    out.appendLine("  Emissor: ${cert.issuerDN.name}")
                    out.appendLine(
                        "  Validade: ${cert.notBefore} até ${cert.notAfter}"
                    )
                    out.appendLine("  Assinatura: ${cert.sigAlgName}")
                }
            }
            val leaf = certs.firstOrNull() as? X509Certificate
            if (leaf != null) {
                val verified = HttpsURLConnection.getDefaultHostnameVerifier()
                    .verify(host, session)
                out.appendLine("Hostname verification: ${if (verified) "OK" else "FALHOU"}")
            }
        } catch (e: Exception) {
            out.appendLine("Handshake TLS: FALHOU")
            appendException(out, e)
        } finally {
            try {
                sslSocket?.close()
            } catch (e: Exception) {
                // fechamento do diagnóstico
            }
        }
    }

    private fun appendException(out: StringBuilder, e: Throwable) {
        var current: Throwable? = e
        var level = 0
        while (current != null) {
            out.appendLine(
                "  " + "causa ".repeat(level) +
                    "${current.javaClass.name}: ${current.message}"
            )
            current = current.cause
            level++
            if (level > 8) break
        }
    }
}
