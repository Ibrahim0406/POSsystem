package pl.com.possystem.payload.dto;

import lombok.Data;

@Data
public class RefreshTokenRequest {
    private String refreshToken;
}
