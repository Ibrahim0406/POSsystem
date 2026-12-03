package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


import java.math.BigDecimal;
import java.time.LocalDateTime;


@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ProductDTO {


    private Long id;


    @NotBlank
    @Size(max = 255)
    private String sku;


    @NotBlank
    @Size(max = 255)
    private String name;


    @NotNull
    @DecimalMin("0.0")
    private BigDecimal mrp;

    private String description;

    @NotNull
    @DecimalMin("0.0")
    private BigDecimal sellingPrice;

    @Size(max = 255)
    private String brand;

    @Size(max = 2000)
    private String imageUrl;

    private CategoryDTO category;

    @NotNull(groups = OnCreate.class)
    private Long categoryId;

    @NotNull(groups = OnCreate.class)
    private Long storeId;


    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    public interface OnCreate extends Default {
    }
}
