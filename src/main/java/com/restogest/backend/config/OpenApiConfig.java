package com.restogest.backend.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "RESTOGEST PRO API",
        version = "1.0.0",
        description = "Contrat backend V1 local. Les montants monétaires sont tronqués à deux décimales.",
        license = @License(name = "Propriétaire")
    ),
    servers = {
        @Server(url = "/", description = "Serveur courant")
    },
    security = @SecurityRequirement(name = "bearerAuth")
)
@SecurityScheme(
    name = "bearerAuth",
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    description = "Jeton retourné par POST /api/v1/auth/login"
)
@SecurityScheme(
    name = "syncToken",
    type = SecuritySchemeType.APIKEY,
    in = SecuritySchemeIn.HEADER,
    paramName = "X-Restogest-Sync-Token",
    description = "Secret service-à-service réservé au profil cloud-replica"
)
public class OpenApiConfig {}
