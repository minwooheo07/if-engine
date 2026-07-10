package com.ifengine.engine.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** "${VAR}" 문법을 환경변수/프로퍼티 값으로 치환. 인증정보를 DB에 평문으로 넣지 않기 위함. */
@Component
@RequiredArgsConstructor
@Slf4j
public class EnvResolver {

    private static final Pattern ENV = Pattern.compile("\\$\\{([^}]+)}");

    private final Environment env;

    public String resolve(String raw) {
        if (raw == null) return null;
        Matcher m = ENV.matcher(raw);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String key = m.group(1);
            String v = env.getProperty(key);
            if (v == null) v = System.getenv(key);
            if (v == null) {
                log.warn("[ENV] 미설정 변수: {} (환경변수/프로퍼티 확인)", key);
                v = "";
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(v));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
