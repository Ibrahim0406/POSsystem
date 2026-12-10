package pl.com.possystem.payload.dto;

import lombok.Data;

@Data
public class StoreProfileDTO {

    private Long id;

    private String brand;

    private String description;

    private String storeType;

    private StoreContactDTO contact;
}
