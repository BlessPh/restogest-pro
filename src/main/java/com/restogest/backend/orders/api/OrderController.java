package com.restogest.backend.orders.api;
import static com.restogest.backend.orders.dto.OrderDtos.*;import com.restogest.backend.orders.service.OrderService;import jakarta.validation.Valid;import java.security.Principal;import org.springframework.data.domain.*;import org.springframework.http.HttpStatus;import org.springframework.security.access.prepost.PreAuthorize;import org.springframework.web.bind.annotation.*;

@RestController@RequestMapping("/api/v1")
public class OrderController {
 private final OrderService service;public OrderController(OrderService service){this.service=service;}
 @GetMapping("/tables")public Page<TableResponse>tables(@RequestParam(required=false)Long salesPointId,Pageable p,Principal u){return service.tables(salesPointId,p,u.getName());}
 @PostMapping("/tables")@ResponseStatus(HttpStatus.CREATED)@PreAuthorize("hasAnyRole('ADMIN','GERANT')")public TableResponse table(@Valid@RequestBody TableRequest r){return service.createTable(r);}
 @PutMapping("/tables/{id}")@PreAuthorize("hasAnyRole('ADMIN','GERANT')")public TableResponse table(@PathVariable long id,@Valid@RequestBody TableRequest r){return service.updateTable(id,r);}
 @PostMapping("/tables/{id}/sessions")@ResponseStatus(HttpStatus.CREATED)@PreAuthorize("hasAnyRole('SERVEUR','RESPONSABLE_PDV')")public TableSessionResponse open(@PathVariable long id,@RequestHeader("Idempotency-Key")String key,@Valid@RequestBody OpenTableSessionRequest r,Principal u){return service.openSession(id,r,key,u.getName());}
 @GetMapping("/table-sessions/{id}")public TableSessionResponse session(@PathVariable long id,Principal u){return service.session(id,u.getName());}
 @PatchMapping("/table-sessions/{id}/guests")@PreAuthorize("hasAnyRole('SERVEUR','RESPONSABLE_PDV')")public TableSessionResponse guests(@PathVariable long id,@Valid@RequestBody GuestsRequest r,Principal u){return service.guests(id,r,u.getName());}
 @PostMapping("/table-sessions/{id}/reassign-server")@PreAuthorize("hasAnyRole('GERANT','RESPONSABLE_PDV')")public TableSessionResponse reassign(@PathVariable long id,@Valid@RequestBody ReassignServerRequest r,Principal u){return service.reassign(id,r,u.getName());}
 @GetMapping("/table-sessions/{id}/orders")public Page<OrderResponse>orders(@PathVariable long id,Pageable p,Principal u){return service.listOrders(id,p,u.getName());}
 @PostMapping("/table-sessions/{id}/orders")@ResponseStatus(HttpStatus.CREATED)@PreAuthorize("hasRole('SERVEUR')")public OrderResponse order(@PathVariable long id,@RequestHeader("Idempotency-Key")String key,@Valid@RequestBody OrderRequest r,Principal u){return service.createOrder(id,r,key,u.getName());}
 @PostMapping("/orders/{id}/items")@ResponseStatus(HttpStatus.CREATED)@PreAuthorize("hasRole('SERVEUR')")public OrderItemResponse item(@PathVariable long id,@RequestHeader("Idempotency-Key")String key,@Valid@RequestBody OrderItemRequest r,Principal u){return service.addItem(id,r,key,u.getName());}
 @PatchMapping("/orders/{id}/items/{itemId}")@PreAuthorize("hasRole('SERVEUR')")public OrderItemResponse item(@PathVariable long id,@PathVariable long itemId,@Valid@RequestBody OrderItemPatchRequest r,Principal u){return service.patchItem(id,itemId,r,u.getName());}
 @PostMapping("/orders/{id}/submit")@PreAuthorize("hasRole('SERVEUR')")public OrderResponse submit(@PathVariable long id,@RequestHeader("Idempotency-Key")String key,@RequestBody(required=false)@Valid SubmitOrderRequest r,Principal u){return service.submit(id,r,key,u.getName());}
 @PostMapping("/orders/{id}/cancel")@PreAuthorize("hasAnyRole('GERANT','RESPONSABLE_PDV')")public OrderResponse cancel(@PathVariable long id,@RequestHeader("Idempotency-Key")String key,@Valid@RequestBody CancelRequest r,Principal u){return service.cancel(id,r,key,u.getName());}
 @GetMapping("/table-sessions/{id}/bill")public BillDetail bill(@PathVariable long id,Principal u){return service.bill(id,u.getName());}
 @PostMapping("/table-sessions/{id}/request-bill")@PreAuthorize("hasRole('SERVEUR')")public BillDetail requestBill(@PathVariable long id,Principal u){return service.requestBill(id,u.getName());}
 @PostMapping("/table-sessions/{id}/close")@PreAuthorize("hasAnyRole('CAISSIER','GERANT')")public TableSessionResponse close(@PathVariable long id,Principal u){return service.close(id,u.getName());}
}
