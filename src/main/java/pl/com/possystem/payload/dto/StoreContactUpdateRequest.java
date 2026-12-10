package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StoreContactUpdateRequest {

    @Size(max = 255)
    private String address;

    @Size(max = 255)
    private String phone;

    @Email
    @Size(max = 255)
    private String email;
}
