package pl.com.possystem.payload.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import pl.com.possystem.entity.Order;
import pl.com.possystem.entity.Product;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderItemDTO {


    private Long id;

    @NotNull
    @Positive
    private Integer quantity;

    private BigDecimal price;

    private ProductDTO product;

    @NotNull
    private Long productId;

    private Long orderId;

}
