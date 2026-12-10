package pl.com.possystem.payload.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StoreProfileUpdateRequest {

    @NotBlank
    @Size(max = 255)
    private String brand;

    @Size(max = 255)
    private String description;

    @Size(max = 255)
    private String storeType;

    @Valid
    private StoreContactUpdateRequest contact;
}
