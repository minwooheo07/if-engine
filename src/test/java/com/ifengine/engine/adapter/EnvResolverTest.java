package com.ifengine.engine.adapter;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class EnvResolverTest {

    @Test
    void 환경변수값으로_치환한다() {
        MockEnvironment env = new MockEnvironment();
        env.setProperty("MY_KEY", "secret123");
        EnvResolver resolver = new EnvResolver(env);

        assertThat(resolver.resolve("${MY_KEY}")).isEqualTo("secret123");
    }

    @Test
    void 미설정변수는_빈문자열로_치환한다() {
        EnvResolver resolver = new EnvResolver(new MockEnvironment());
        assertThat(resolver.resolve("${UNSET_VAR}")).isEqualTo("");
    }

    @Test
    void 치환대상없으면_원문그대로() {
        EnvResolver resolver = new EnvResolver(new MockEnvironment());
        assertThat(resolver.resolve("plain-value")).isEqualTo("plain-value");
    }
}
