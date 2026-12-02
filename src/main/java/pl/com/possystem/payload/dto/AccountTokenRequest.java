package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AccountTokenRequest {
    @NotBlank
    private String token;
}
