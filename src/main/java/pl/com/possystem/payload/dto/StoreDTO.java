package pl.com.possystem.payload.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import pl.com.possystem.domain.StoreStatus;
import pl.com.possystem.entity.StoreContact;

import java.time.LocalDateTime;

@Data
public class StoreDTO {


    private Long id;

    @NotBlank
    @Size(max = 255)
    private String brand;

    private UserDTO storeAdmin;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Size(max = 255)
    private String description;

    @Size(max = 255)
    private String storeType;

    private StoreStatus status;

    @Valid
    private StoreContact contact;
}
