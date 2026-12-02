package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.UserRole;

import java.time.LocalDateTime;

@Data
public class UserDTO {

    private Long id;

    @Size(max = 255)
    private String fullName;

    @NotBlank
    @Email
    @Size(max = 255)
    private String email;

    @Size(max = 255)
    private String phone;

    private UserRole role;

    private AccountStatus status;

    @Size(max = 72)
    private String password;

    private Long storeId;

    private Long branchId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime lastLogin;

}
