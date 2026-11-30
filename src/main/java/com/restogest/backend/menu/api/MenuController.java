package com.restogest.backend.menu.api;

import static com.restogest.backend.menu.dto.MenuDtos.*;
import com.restogest.backend.menu.service.MenuService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/menu")
public class MenuController {
    private final MenuService service;public MenuController(MenuService service){this.service=service;}
    @GetMapping("/categories")public Page<MenuCategoryResponse> categories(Pageable p){return service.categories(p);}
    @PostMapping("/categories")@ResponseStatus(HttpStatus.CREATED)@PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public MenuCategoryResponse category(@Valid@RequestBody MenuCategoryRequest r){return service.createCategory(r);}
    @GetMapping("/foods")public Page<MenuItemResponse> foods(@RequestParam(required=false)Long salesPointId,@RequestParam(defaultValue="false")boolean availableOnly,Pageable p){return service.items("FOOD",salesPointId,availableOnly,p);}
    @GetMapping("/drinks")public Page<MenuItemResponse> drinks(@RequestParam(required=false)Long salesPointId,@RequestParam(defaultValue="false")boolean availableOnly,Pageable p){return service.items("DRINK",salesPointId,availableOnly,p);}
    @GetMapping("/items/{id}")public MenuItemResponse item(@PathVariable long id,@RequestParam(required=false)Long salesPointId){return service.item(id,salesPointId);}
    @PostMapping("/items")@ResponseStatus(HttpStatus.CREATED)@PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public MenuItemResponse item(@Valid@RequestBody MenuItemRequest r,Principal user){return service.create(r,user.getName());}
    @PutMapping("/items/{id}")@PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public MenuItemResponse item(@PathVariable long id,@Valid@RequestBody MenuItemRequest r,Principal user){return service.update(id,r,user.getName());}
    @PatchMapping("/items/{id}/availability")@PreAuthorize("hasAnyRole('ADMIN','GERANT')")
    public MenuItemResponse availability(@PathVariable long id,@Valid@RequestBody AvailabilityRequest r){return service.availability(id,r);}
    @GetMapping("/items/{id}/prices")@PreAuthorize("hasAnyRole('ADMIN','GERANT','PROPRIETAIRE')")
    public List<MenuPriceResponse> prices(@PathVariable long id){return service.priceHistory(id);}
}
