package com.restogest.backend.menu.service;
import static com.restogest.backend.menu.dto.MenuDtos.*;import static org.assertj.core.api.Assertions.*;import static org.mockito.ArgumentMatchers.*;import static org.mockito.Mockito.*;
import com.restogest.backend.common.exception.ApiException;import com.restogest.backend.inventory.repository.InventoryRepository;import com.restogest.backend.menu.repository.MenuRepository;import java.math.BigDecimal;import java.util.List;import org.junit.jupiter.api.*;

class MenuServiceTest {
 private MenuRepository menu;private InventoryRepository inventory;private MenuService service;
 @BeforeEach void setup(){menu=mock(MenuRepository.class);inventory=mock(InventoryRepository.class);service=new MenuService(menu,inventory);}
 @Test void foodCannotDriveIngredientStock(){when(menu.category(1L)).thenReturn(new MenuCategoryResponse("1","PLATS","Plats","FOOD",true));MenuItemRequest r=request(new DrinkStockLinkInput("20",BigDecimal.ONE));assertThatThrownBy(()->service.create(r,"admin")).isInstanceOfSatisfying(ApiException.class,e->assertThat(e.code()).isEqualTo("FOOD_STOCK_LINK_FORBIDDEN"));}
 @Test void drinkRequiresPhysicalBottleProduct(){when(menu.category(1L)).thenReturn(new MenuCategoryResponse("1","BOISSONS","Boissons","DRINK",true));when(menu.bottleDrinkProduct(20L)).thenReturn(false);assertThatThrownBy(()->service.create(request(new DrinkStockLinkInput("20",BigDecimal.ONE)),"admin")).isInstanceOfSatisfying(ApiException.class,e->assertThat(e.code()).isEqualTo("INVALID_DRINK_PRODUCT"));}
 @Test void rejectsDuplicatePriceForSameScopeAndCurrency(){when(menu.category(1L)).thenReturn(new MenuCategoryResponse("1","PLATS","Plats","FOOD",true));MenuPriceInput p=new MenuPriceInput("2","USD",new BigDecimal("10"),null);MenuItemRequest r=new MenuItemRequest("X","X","1",null,null,true,"AUTO",List.of(p,p),List.of(),null);assertThatThrownBy(()->service.create(r,"admin")).isInstanceOfSatisfying(ApiException.class,e->assertThat(e.code()).isEqualTo("DUPLICATE_PRICE"));}
 private MenuItemRequest request(DrinkStockLinkInput link){return new MenuItemRequest("ITEM","Article","1",null,null,true,"AUTO",List.of(new MenuPriceInput(null,"USD",new BigDecimal("2"),null)),List.of(),link);}
}
