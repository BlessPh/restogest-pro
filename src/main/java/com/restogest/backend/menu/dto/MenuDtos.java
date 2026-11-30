package com.restogest.backend.menu.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class MenuDtos {
    private MenuDtos(){}
    public record MenuCategoryRequest(@NotBlank @Size(max=50)String code,@NotBlank @Size(max=100)String name,
                                      @Pattern(regexp="FOOD|DRINK")String type,Boolean active){}
    public record MenuCategoryResponse(String id,String code,String name,String type,boolean active){}
    public record MenuPriceInput(String salesPointId,@NotBlank @Pattern(regexp="[A-Z]{3}")String currencyCode,
                                 @NotNull @DecimalMin("0.00")BigDecimal amount,Instant validFrom){}
    public record MenuPriceResponse(String id,String salesPointId,String currencyCode,BigDecimal amount,
                                    Instant validFrom,Instant validTo){}
    public record MenuOptionInput(@NotBlank @Size(max=50)String code,@NotBlank @Size(max=100)String label,
                                  @NotNull BigDecimal priceDelta,Boolean active){}
    public record MenuOptionResponse(String id,String code,String label,BigDecimal priceDelta,boolean active){}
    public record DrinkStockLinkInput(@NotBlank String productId,@NotNull @DecimalMin("1")BigDecimal bottlesPerItem){}
    public record DrinkStockLinkResponse(String productId,String productName,BigDecimal bottlesPerItem){}
    public record MenuItemRequest(@NotBlank @Size(max=50)String code,@NotBlank @Size(max=180)String name,
                                  @NotBlank String menuCategoryId,@Size(max=5000)String description,
                                  @Size(max=500)String imagePath,Boolean active,
                                  @Pattern(regexp="AUTO|UNAVAILABLE")String availabilityOverride,
                                  @NotEmpty List<@Valid MenuPriceInput> prices,
                                  List<@Valid MenuOptionInput> options,
                                  @Valid DrinkStockLinkInput drinkStockLink){}
    public record AvailabilityRequest(@NotBlank @Pattern(regexp="AUTO|UNAVAILABLE")String availabilityOverride){}
    public record MenuItemResponse(String id,String code,String name,String description,String imagePath,
                                   String type,boolean active,String availabilityOverride,boolean available,
                                   List<MenuPriceResponse> currentPrices,List<MenuOptionResponse> options,
                                   DrinkStockLinkResponse drinkStockLink){}
}
