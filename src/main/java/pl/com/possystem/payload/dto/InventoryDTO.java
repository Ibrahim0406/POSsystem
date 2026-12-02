package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.groups.Default;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pl.com.possystem.entity.Branch;
import pl.com.possystem.entity.Product;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryDTO {


    private Long id;

    private BranchDTO branch;

    private ProductDTO product;

    @NotNull(groups = OnCreate.class)
    private Long branchId;

    @NotNull(groups = OnCreate.class)
    private Long productId;

    @NotNull
    @PositiveOrZero
    private Integer quantity;

    private LocalDateTime lastUpdated;

    public interface OnCreate extends Default {
    }
}
