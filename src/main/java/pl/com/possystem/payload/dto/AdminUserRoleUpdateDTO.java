package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;
import pl.com.possystem.domain.UserRole;

@Data
public class AdminUserRoleUpdateDTO {
    @NotNull
    private UserRole role;
}
