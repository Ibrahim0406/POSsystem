package pl.com.possystem.payload.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import pl.com.possystem.entity.StoreContact;

@Data
public class TenantRegistrationRequest {

    @NotBlank
    @Size(max = 255)
    private String ownerFullName;
    @NotBlank
    @Email
    @Size(max = 255)
    private String ownerEmail;
    @NotBlank
    @Size(min = 8, max = 72)
    private String ownerPassword;
    @Size(max = 255)
    private String ownerPhone;
    @NotBlank
    @Size(max = 255)
    private String storeBrand;
    @Size(max = 255)
    private String storeDescription;
    @Size(max = 255)
    private String storeType;
    @Valid
    private StoreContact contact;
}
