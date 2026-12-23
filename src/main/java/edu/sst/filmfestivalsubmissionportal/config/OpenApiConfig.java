package edu.sst.filmfestivalsubmissionportal.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME_NAME = "bearerAuth";

    @Bean
    public OpenAPI filmFestivalOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Film Festival Submission Portal API")
                        .version("1.0.0")
                        .description("""
                                REST API for filmmakers to submit films, organizers to manage festivals, \
                                jury assignments, and decisions, and reviewers to evaluate assigned films.

                                Authenticate via POST /api/auth/login or POST /api/auth/register/filmmaker \
                                and click "Authorize" with the returned JWT access token.
                                """))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name(SECURITY_SCHEME_NAME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste a signed JWT access token (without the 'Bearer ' prefix).")));
    }
}
