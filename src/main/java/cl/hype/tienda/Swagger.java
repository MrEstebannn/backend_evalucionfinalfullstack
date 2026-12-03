package cl.hype.tienda;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.*;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info=@Info(title="Hype Academic", version="v1", description="Catálogo, compras y gestión de la academia de danza."), security=@SecurityRequirement(name="JWT"))
@SecurityScheme(name="JWT", type=SecuritySchemeType.HTTP, scheme="bearer", bearerFormat="JWT")
class Swagger {}
