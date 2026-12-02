package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.UserRole;

@Data
public class AdminUserCreateDTO {
    @NotBlank
    @Size(max = 255)
    private String fullName;
    @NotBlank
    @Email
    @Size(max = 255)
    private String email;
    @NotBlank
    @Size(min = 8, max = 72)
    private String password;
    @Size(max = 255)
    private String phone;
    @NotNull
    private UserRole role;
    private AccountStatus status;
    private Long storeId;
    private Long branchId;
}
