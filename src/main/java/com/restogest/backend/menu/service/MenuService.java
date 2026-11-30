package com.restogest.backend.menu.service;

import static com.restogest.backend.menu.dto.MenuDtos.*;

import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.inventory.repository.InventoryRepository;
import com.restogest.backend.menu.repository.MenuRepository;
import com.restogest.backend.menu.repository.MenuRepository.ItemBase;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MenuService {
    private final MenuRepository menu;private final InventoryRepository inventory;
    public MenuService(MenuRepository menu,InventoryRepository inventory){this.menu=menu;this.inventory=inventory;}
    @Transactional(readOnly=true)public Page<MenuCategoryResponse> categories(Pageable p){return menu.categories(page(p));}
    @Transactional public MenuCategoryResponse createCategory(MenuCategoryRequest r){return menu.createCategory(r);}

    @Transactional(readOnly=true)
    public Page<MenuItemResponse> items(String type,Long salesPointId,boolean availableOnly,Pageable p){
        String normalized=type==null?null:type.toUpperCase(java.util.Locale.ROOT);
        if(availableOnly){Pageable requested=page(p);List<MenuItemResponse> all=menu.allItemIds(normalized).stream().map(id->response(id,salesPointId)).filter(MenuItemResponse::available).toList();int from=(int)Math.min(requested.getOffset(),all.size());int to=Math.min(from+requested.getPageSize(),all.size());return new PageImpl<>(all.subList(from,to),requested,all.size());}
        Page<Long> ids=menu.itemIds(normalized,page(p));
        List<MenuItemResponse> content=ids.getContent().stream().map(id->response(id,salesPointId))
            .toList();
        return new PageImpl<>(content,ids.getPageable(),ids.getTotalElements());
    }
    @Transactional(readOnly=true)public MenuItemResponse item(long id,Long salesPointId){required(id);return response(id,salesPointId);}

    @Transactional
    public MenuItemResponse create(MenuItemRequest request,String username){validate(request);long actor=inventory.userId(username);long id=menu.createItem(request);applyChildren(id,request,actor);return response(id,null);}
    @Transactional
    public MenuItemResponse update(long id,MenuItemRequest request,String username){required(id);validate(request);long actor=inventory.userId(username);menu.updateItem(id,request);applyChildren(id,request,actor);return response(id,null);}
    @Transactional public MenuItemResponse availability(long id,AvailabilityRequest r){required(id);menu.availability(id,r.availabilityOverride());return response(id,null);}
    @Transactional(readOnly=true)public List<MenuPriceResponse> priceHistory(long id){required(id);return menu.priceHistory(id);}

    private void applyChildren(long itemId,MenuItemRequest r,long actor){Instant now=Instant.now();for(MenuPriceInput price:r.prices()){Instant from=price.validFrom()==null?now:price.validFrom();Instant previous=menu.latestPriceStart(itemId,price.salesPointId(),price.currencyCode());if(previous!=null&&from.isBefore(previous))throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_PRICE_PERIOD","Une nouvelle version de prix ne peut pas précéder la précédente");menu.addPrice(itemId,price,actor,now);}menu.replaceOptions(itemId,r.options()==null?List.of():r.options());menu.replaceStockLink(itemId,r.drinkStockLink());}
    private void validate(MenuItemRequest r){MenuCategoryResponse category=menu.category(id(r.menuCategoryId()));if(category==null||!category.active())throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_MENU_CATEGORY","Catégorie de menu inconnue ou inactive");var keys=new HashSet<String>();for(MenuPriceInput price:r.prices()){String key=(price.salesPointId()==null?"GLOBAL":price.salesPointId())+":"+price.currencyCode();if(!keys.add(key))throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"DUPLICATE_PRICE","Un seul prix par PDV et devise est accepté dans une requête");}if("DRINK".equals(category.type())){if(r.drinkStockLink()==null)throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"DRINK_STOCK_LINK_REQUIRED","Une boisson doit référencer un produit physique");long product=id(r.drinkStockLink().productId());if(!menu.bottleDrinkProduct(product))throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_DRINK_PRODUCT","Le produit physique doit être une boisson stockée en bouteilles");if(r.drinkStockLink().bottlesPerItem().stripTrailingZeros().scale()>0)throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_BOTTLE_QUANTITY","Le nombre de bouteilles doit être entier");}else if(r.drinkStockLink()!=null)throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"FOOD_STOCK_LINK_FORBIDDEN","Un plat ne peut pas piloter le stock d'ingrédients");}
    private MenuItemResponse response(long id,Long salesPointId){ItemBase b=required(id);return new MenuItemResponse(Long.toString(b.id()),b.code(),b.name(),b.description(),b.imagePath(),b.type(),b.active(),b.availabilityOverride(),menu.available(id,b.type(),salesPointId),menu.currentPrices(id),menu.options(id,true),menu.stockLink(id));}
    private ItemBase required(long id){ItemBase b=menu.itemBase(id);if(b==null)throw new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Article de menu inconnu");return b;}
    private static Pageable page(Pageable p){return PageRequest.of(Math.max(0,p.getPageNumber()),Math.min(100,Math.max(1,p.getPageSize())));}
    private static long id(String v){try{return Long.parseLong(v);}catch(Exception e){throw new IllegalArgumentException("Identifiant invalide");}}
}

