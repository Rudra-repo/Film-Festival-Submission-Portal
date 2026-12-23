package edu.sst.filmfestivalsubmissionportal.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.jwt")
@Getter
@Setter
public class JwtProperties {

    /** Base64-encoded secret key (minimum 32 bytes / 256 bits decoded). */
    private String secret;

    /** Token validity duration in milliseconds (default: 24 hours). */
    private long expirationMs = 86_400_000L;
}
