package pl.com.possystem.payload.response;


import lombok.Data;
import pl.com.possystem.domain.StoreStatus;
import pl.com.possystem.payload.dto.UserDTO;

import java.time.LocalDateTime;

@Data
public class AuthResponse {

    private String jwt;

    private String refreshToken;

    private long expiresIn;

    private LocalDateTime refreshTokenExpiresAt;

    private String message;

    private UserDTO user;

    private StoreStatus storeStatus;

    private boolean emailVerificationRequired;
}
