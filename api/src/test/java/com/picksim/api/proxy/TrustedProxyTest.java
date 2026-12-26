package com.picksim.api.proxy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The test client connects from this computer, which is the trusted proxy by default. */
class TrustedProxyTest extends ProxyTestSupport {

    @Test
    void rateLimitBlocksTheClientBehindTheProxyNotTheProxyItself() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThat(getWarehouses("guess-" + i, "X-Forwarded-For", "203.0.113.5").statusCode()).isEqualTo(401);
        }

        assertThat(getWarehouses(RIGHT_PASSWORD, "X-Forwarded-For", "203.0.113.5").statusCode()).isEqualTo(429);
        // Another client using the same proxy is not affected.
        assertThat(getWarehouses(RIGHT_PASSWORD, "X-Forwarded-For", "203.0.113.6").statusCode()).isEqualTo(200);
    }

    @Test
    void sendsHstsOnlyWhenTheProxyReceivedHttps() throws Exception {
        var overHttps = getWarehouses(RIGHT_PASSWORD, "X-Forwarded-For", "203.0.113.20", "X-Forwarded-Proto", "https");
        var overHttp = getWarehouses(RIGHT_PASSWORD, "X-Forwarded-For", "203.0.113.21");

        assertThat(overHttps.headers().firstValue("Strict-Transport-Security"))
                .hasValueSatisfying(value -> assertThat(value).contains("max-age=31536000"));
        // Over plain HTTP the header is not sent: an attacker in the middle could remove or change it anyway.
        assertThat(overHttp.headers().firstValue("Strict-Transport-Security")).isEmpty();
    }
}
