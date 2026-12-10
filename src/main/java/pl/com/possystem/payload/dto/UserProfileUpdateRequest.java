package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserProfileUpdateRequest {

    @NotBlank
    @Size(max = 255)
    private String fullName;

    @Size(max = 255)
    private String phone;
}
