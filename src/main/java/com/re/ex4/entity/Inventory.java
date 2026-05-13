package com.re.ex4.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "inventory")
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Data
public class Inventory {
    @Id
    @Column(name = "product_id")
    private Long productId;

    @Column(name = "available_stock")
    private Integer availableStock;
}
