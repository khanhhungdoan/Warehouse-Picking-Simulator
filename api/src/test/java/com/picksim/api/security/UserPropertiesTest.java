package com.picksim.api.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/** Uses the real application.yaml, because the mistake to prevent is in how it reads the variables. */
class UserPropertiesTest {

    private static final String GOOD_PASSWORD = "a-long-password";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(TestConfig.class);

    @Test
    void refusesToStartWhenAPasswordIsMissing() {
        runner.withPropertyValues("ADMIN_PASSWORD=" + GOOD_PASSWORD)
                .run(context -> assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("PLANNER_PASSWORD must have at least"));
    }

    @Test
    void refusesShortPasswordsWithoutRepeatingThemInTheError() {
        runner.withPropertyValues("ADMIN_PASSWORD=short-one", "PLANNER_PASSWORD=" + GOOD_PASSWORD)
                .run(context -> assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("ADMIN_PASSWORD must have at least")
                        .hasMessageNotContaining("short-one"));
    }

    @Test
    void refusesPasswordsLongerThan72BytesEvenWhenUnder72Characters() {
        String twoByteLetters = "ä".repeat(40); // 40 characters, 80 bytes

        runner.withPropertyValues("ADMIN_PASSWORD=" + twoByteLetters, "PLANNER_PASSWORD=" + GOOD_PASSWORD)
                .run(context -> assertThat(context).getFailure().rootCause()
                        .hasMessageContaining("ADMIN_PASSWORD must be at most 72 bytes"));
    }

    @Test
    void startsWithGoodPasswordsAndHidesThemWhenPrinted() {
        runner.withPropertyValues("ADMIN_PASSWORD=" + GOOD_PASSWORD, "PLANNER_PASSWORD=" + GOOD_PASSWORD)
                .run(context -> assertThat(context.getBean(UserProperties.class).toString())
                        .doesNotContain(GOOD_PASSWORD));
    }

    @Configuration
    @EnableConfigurationProperties(UserProperties.class)
    static class TestConfig {
    }
}
