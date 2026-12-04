package com.example.recria.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

import java.util.Locale;

/**
 * 画面表示の共通設定。
 * 日本語専用のアプリなので、ブラウザの言語設定に関係なく日本語で表示する
 * （例：日付の曜日が「Tue」ではなく「火」になる）。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Bean
    public LocaleResolver localeResolver() {
        return new FixedLocaleResolver(Locale.JAPAN);
    }
}
