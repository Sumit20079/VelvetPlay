package com.music.velvet

import com.music.bitchord.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException

class TroubleTest {
    @Test fun saysItInWordsForAPerson() {
        assertEquals(R.string.no_internet_connection, UnknownHostException("Unable to resolve host \"music.youtube.com\"").trouble())
        assertEquals(R.string.connection_trouble, SocketTimeoutException("timeout").trouble())
        assertEquals(R.string.connection_trouble, SSLHandshakeException("java.security.cert.CertPathValidatorException: Trust anchor for certification path not found.").trouble())
        assertEquals(R.string.connection_trouble, RuntimeException("load failed", SocketTimeoutException()).trouble())
        assertEquals(R.string.youtube_request_rejected, IllegalStateException("HTTP 401").trouble())
        assertEquals(R.string.no_tracks_here, IllegalStateException("No tracks here").trouble())
        assertEquals(R.string.something_went_wrong, CertificateException("x").trouble())
    }
}
