package com.picksim.api.proxy;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/** Only 192.0.2.1 is trusted here, so the test client on this computer is just an ordinary client. */
@TestPropertySource(properties = "TRUSTED_PROXY=192\\.0\\.2\\.1")
class UntrustedProxyTest extends ProxyTestSupport {

    @Test
    void fakeForwardedForHeadersDoNotGetAroundTheRateLimit() throws Exception {
        // An attacker sends a new fake address with every guess.
        for (int i = 0; i < 5; i++) {
            assertThat(getWarehouses("guess-" + i, "X-Forwarded-For", "198.51.100." + i).statusCode()).isEqualTo(401);
        }

        // The header was ignored, so all five guesses counted against the real address.
        assertThat(getWarehouses(RIGHT_PASSWORD, "X-Forwarded-For", "198.51.100.99").statusCode()).isEqualTo(429);
    }
}
