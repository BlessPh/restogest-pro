package com.restogest.backend.inventory.freezer.service;

import static com.restogest.backend.inventory.freezer.dto.FreezerDtos.*;

import com.restogest.backend.common.exception.ApiException;
import com.restogest.backend.common.util.RequestHasher;
import com.restogest.backend.inventory.freezer.repository.FreezerRepository;
import com.restogest.backend.inventory.freezer.repository.FreezerRepository.ReservationRow;
import com.restogest.backend.inventory.repository.InventoryRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FreezerService {
    private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);
    private final FreezerRepository freezers;
    private final InventoryRepository inventory;
    private final RequestHasher hasher;

    public FreezerService(FreezerRepository freezers,InventoryRepository inventory,RequestHasher hasher){
        this.freezers=freezers;this.inventory=inventory;this.hasher=hasher;
    }

    @Transactional(readOnly=true)
    public Page<FreezerResponse> list(Long salesPointId,Pageable pageable,String username){
        requireScope(username,salesPointId);if(salesPointId!=null)requireSalesPointAccess(username,salesPointId);
        return freezers.freezers(salesPointId,page(pageable));
    }

    @Transactional
    public FreezerResponse create(FreezerRequest request){
        long salesPointId=id(request.salesPointId());requireSalesPoint(salesPointId);
        return freezers.freezer(freezers.createFreezer(request));
    }

    @Transactional
    public FreezerResponse update(long freezerId,FreezerRequest request){
        if(freezers.freezer(freezerId)==null)throw notFound("Congélateur inconnu");
        requireSalesPoint(id(request.salesPointId()));freezers.updateFreezer(freezerId,request);return freezers.freezer(freezerId);
    }

    @Transactional
    public ReplenishmentResponse replenish(ReplenishmentRequest request,String key,String username){
        requireKey(key);long freezerId=id(request.freezerId());FreezerResponse freezer=requiredFreezer(freezerId);
        if(!freezer.active())throw conflict("INVALID_STATE","Le congélateur est inactif");
        long salesPointId=id(freezer.salesPointId());requireSalesPointAccess(username,salesPointId);
        String hash=hasher.hash(request);var claim=inventory.claimIdempotency(key,"CONFIRM_FREEZER_REPLENISHMENT",hash);
        verifyClaim(claim.requestHash(),hash);if(claim.resourceId()!=null)return freezers.replenishment(claim.resourceId());

        var exit=freezers.exitByCode(request.stockExitCode());
        if(exit==null)throw notFound("Sortie de dépôt inconnue");
        if(!"VALIDATED".equals(exit.status()))throw conflict("INVALID_STATE","La sortie doit être validée par le magasinier");
        var lines=freezers.replenishableLines(exit.id());
        if(lines.isEmpty())throw conflict("INVALID_STATE","La sortie ne contient aucune ligne");
        for(var line:lines){
            if(!"DRINK".equals(line.categoryCode())||!"BOTTLE".equals(line.baseUnitCode()))
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_REPLENISHMENT",
                    "Une sortie de réassort doit contenir uniquement des boissons dont l'unité de base est la bouteille");
            if(line.bottles().stripTrailingZeros().scale()>0)
                throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_BOTTLE_QUANTITY",
                    "Le réassort doit produire un nombre entier de bouteilles");
        }
        long actorId=inventory.userId(username);Instant now=Instant.now();
        long headerId=freezers.insertReplenishment(code("REA",now),exit.id(),freezerId,actorId,now,key,hash);
        for(var line:lines){
            long lineId=freezers.insertReplenishmentLine(headerId,line.exitLineId(),line.productId(),line.bottles());
            freezers.lockBalance(freezerId,line.productId());
            freezers.updateBalance(freezerId,line.productId(),line.bottles(),BigDecimal.ZERO);
            freezers.movement(freezerId,line.productId(),line.bottles(),BigDecimal.ZERO,"REPLENISHMENT",
                "FREEZER_REPLENISHMENT_LINE",lineId,actorId,now);
        }
        inventory.completeIdempotency(key,"CONFIRM_FREEZER_REPLENISHMENT","FREEZER_REPLENISHMENT",headerId);
        return freezers.replenishment(headerId);
    }

    @Transactional(readOnly=true)
    public Page<ReplenishmentResponse> replenishments(Long freezerId,Pageable pageable,String username){
        if(freezerId==null){requireGlobal(username);}else requireSalesPointAccess(username,id(requiredFreezer(freezerId).salesPointId()));
        return freezers.replenishments(freezerId,page(pageable));
    }

    @Transactional(readOnly=true)
    public Page<FreezerStockResponse> stocks(Long salesPointId,Long freezerId,Pageable pageable,String username){
        if(freezerId!=null){FreezerResponse f=requiredFreezer(freezerId);long fPdv=id(f.salesPointId());
            if(salesPointId!=null&&salesPointId!=fPdv)throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_FILTER","Le congélateur n'appartient pas à ce PDV");
            requireSalesPointAccess(username,fPdv);
        }else{requireScope(username,salesPointId);if(salesPointId!=null)requireSalesPointAccess(username,salesPointId);}
        return freezers.stocks(salesPointId,freezerId,page(pageable));
    }

    @Transactional(readOnly=true)
    public Page<FreezerMovementResponse> movements(Long freezerId,Pageable pageable,String username){
        if(freezerId==null)requireGlobal(username);else requireSalesPointAccess(username,id(requiredFreezer(freezerId).salesPointId()));
        return freezers.movements(freezerId,page(pageable));
    }

    /** Appelé par le futur workflow de soumission de commande, dans sa transaction. */
    @Transactional
    public DrinkReservationResult reserve(long orderItemId,long salesPointId,long productId,BigDecimal bottles,String username){
        validateBottleQuantity(bottles);requireSalesPointAccess(username,salesPointId);requireSalesPoint(salesPointId);
        List<ReservationRow> existing=freezers.lockReservations(orderItemId);
        if(!existing.isEmpty())return validateExisting(existing,salesPointId,productId,bottles);

        List<FreezerRepository.AvailableFreezer> candidates=freezers.lockAvailable(salesPointId,productId);
        BigDecimal totalAvailable=candidates.stream().map(FreezerRepository.AvailableFreezer::available)
            .reduce(BigDecimal.ZERO,BigDecimal::add);
        if(totalAvailable.compareTo(bottles)<0)throw new ApiException(HttpStatus.CONFLICT,"INSUFFICIENT_FREEZER_STOCK",
            "Stock de bouteilles insuffisant",Map.of("requested",bottles.toPlainString(),"available",totalAvailable.toPlainString()));
        long actorId=inventory.userId(username);Instant now=Instant.now();BigDecimal remaining=bottles;
        for(var candidate:candidates){
            if(remaining.signum()==0)break;BigDecimal allocated=candidate.available().min(remaining);
            if(allocated.signum()==0)continue;
            long reservationId=freezers.insertReservation(orderItemId,salesPointId,candidate.freezerId(),productId,allocated,actorId,now);
            freezers.updateBalance(candidate.freezerId(),productId,BigDecimal.ZERO,allocated);
            freezers.movement(candidate.freezerId(),productId,BigDecimal.ZERO,allocated,"RESERVE","DRINK_RESERVATION",reservationId,actorId,now);
            remaining=remaining.subtract(allocated);
        }
        return result(freezers.lockReservations(orderItemId));
    }

    /** Libère une commande annulée avant remise de la boisson. */
    @Transactional
    public DrinkReservationResult release(long orderItemId,String username){
        List<ReservationRow> rows=requiredReservations(orderItemId);requireSalesPointAccess(username,rows.getFirst().salesPointId());
        if(rows.stream().allMatch(r->"RELEASED".equals(r.status())))return result(rows);
        if(rows.stream().anyMatch(r->"CONSUMED".equals(r.status())))throw conflict("INVALID_STATE","Une boisson déjà remise ne peut pas être libérée");
        long actorId=inventory.userId(username);Instant now=Instant.now();
        for(var row:rows){
            freezers.lockBalance(row.freezerId(),row.productId());
            freezers.updateBalance(row.freezerId(),row.productId(),BigDecimal.ZERO,row.quantity().negate());
            freezers.movement(row.freezerId(),row.productId(),BigDecimal.ZERO,row.quantity().negate(),"RELEASE",
                "DRINK_RESERVATION",row.id(),actorId,now);freezers.reservationStatus(row.id(),"RELEASED",now);
        }
        return result(freezers.lockReservations(orderItemId));
    }

    /** Appelé lorsque le bar remet physiquement la boisson au serveur. */
    @Transactional
    public DrinkReservationResult consume(long orderItemId,String username){
        List<ReservationRow> rows=requiredReservations(orderItemId);requireSalesPointAccess(username,rows.getFirst().salesPointId());
        if(rows.stream().allMatch(r->"CONSUMED".equals(r.status())))return result(rows);
        if(rows.stream().anyMatch(r->"RELEASED".equals(r.status())))throw conflict("INVALID_STATE","Une réservation libérée ne peut pas être consommée");
        long actorId=inventory.userId(username);Instant now=Instant.now();
        for(var row:rows){
            freezers.lockBalance(row.freezerId(),row.productId());
            freezers.updateBalance(row.freezerId(),row.productId(),row.quantity().negate(),row.quantity().negate());
            freezers.movement(row.freezerId(),row.productId(),row.quantity().negate(),row.quantity().negate(),"SALE",
                "DRINK_RESERVATION",row.id(),actorId,now);freezers.reservationStatus(row.id(),"CONSUMED",now);
        }
        return result(freezers.lockReservations(orderItemId));
    }

    private DrinkReservationResult validateExisting(List<ReservationRow> rows,long salesPointId,long productId,BigDecimal bottles){
        BigDecimal total=rows.stream().map(ReservationRow::quantity).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(rows.stream().anyMatch(r->r.salesPointId()!=salesPointId||r.productId()!=productId)||total.compareTo(bottles)!=0)
            throw conflict("RESERVATION_CONFLICT","Cette ligne de commande possède déjà une autre réservation");
        return result(rows);
    }
    private List<ReservationRow> requiredReservations(long orderItemId){List<ReservationRow> rows=freezers.lockReservations(orderItemId);if(rows.isEmpty())throw notFound("Réservation de boisson inconnue");return rows;}
    private DrinkReservationResult result(List<ReservationRow> rows){ReservationRow first=rows.getFirst();String status=rows.stream().map(ReservationRow::status).distinct().count()==1?first.status():"MIXED";return new DrinkReservationResult(Long.toString(first.orderItemId()),Long.toString(first.salesPointId()),Long.toString(first.productId()),status,rows.stream().map(ReservationRow::quantity).reduce(BigDecimal.ZERO,BigDecimal::add),rows.stream().map(r->new ReservationAllocation(Long.toString(r.id()),Long.toString(r.freezerId()),r.freezerCode(),r.quantity(),r.status())).toList());}
    private void validateBottleQuantity(BigDecimal value){if(value==null||value.signum()<=0||value.stripTrailingZeros().scale()>0)throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY,"INVALID_BOTTLE_QUANTITY","La quantité doit être un nombre entier positif de bouteilles");}
    private FreezerResponse requiredFreezer(long id){FreezerResponse f=freezers.freezer(id);if(f==null)throw notFound("Congélateur inconnu");return f;}
    private void requireSalesPoint(long id){if(!freezers.salesPointExists(id))throw notFound("Point de vente inconnu ou inactif");}
    private void requireSalesPointAccess(String username,long id){if(global(username))return;if(!freezers.assignedToSalesPoint(username,id))throw new ApiException(HttpStatus.FORBIDDEN,"ACCESS_DENIED","Utilisateur non affecté à ce point de vente");}
    private void requireScope(String username,Long id){if(id==null&&!global(username))throw new ApiException(HttpStatus.BAD_REQUEST,"SALES_POINT_FILTER_REQUIRED","Le filtre salesPointId est obligatoire");}
    private void requireGlobal(String username){if(!global(username))throw new ApiException(HttpStatus.FORBIDDEN,"ACCESS_DENIED","Accès global interdit");}
    private boolean global(String username){return inventory.userHasRole(username,"ADMIN")||inventory.userHasRole(username,"GERANT")||inventory.userHasRole(username,"PROPRIETAIRE");}
    private void requireKey(String key){if(key==null||key.isBlank()||key.length()>100)throw new ApiException(HttpStatus.BAD_REQUEST,"IDEMPOTENCY_KEY_REQUIRED","Un en-tête Idempotency-Key valide est obligatoire");}
    private void verifyClaim(String oldHash,String hash){if(!oldHash.equals(hash))throw conflict("IDEMPOTENCY_CONFLICT","Cette clé a déjà été utilisée avec un autre payload");}
    private ApiException conflict(String code,String message){return new ApiException(HttpStatus.CONFLICT,code,message);}
    private ApiException notFound(String message){return new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND",message);}
    private static Pageable page(Pageable p){return PageRequest.of(Math.max(0,p.getPageNumber()),Math.min(100,Math.max(1,p.getPageSize())));}
    private static long id(String value){try{return Long.parseLong(value);}catch(Exception e){throw new IllegalArgumentException("Identifiant invalide");}}
    private static String code(String prefix,Instant now){return prefix+"-"+DATE.format(now)+"-"+UUID.randomUUID().toString().substring(0,8).toUpperCase();}
}
