package com.restogest.backend.menu.repository;

import static com.restogest.backend.menu.dto.MenuDtos.*;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class MenuRepository {
    private final JdbcTemplate jdbc;
    public MenuRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}

    public Page<MenuCategoryResponse> categories(Pageable p){long total=jdbc.queryForObject("SELECT COUNT(*) FROM menu_categories",Long.class);return new PageImpl<>(jdbc.query("SELECT id,code,name,type,active FROM menu_categories ORDER BY type,name LIMIT ? OFFSET ?",(rs,row)->new MenuCategoryResponse(s(rs.getLong(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5)),p.getPageSize(),p.getOffset()),p,total);}
    public MenuCategoryResponse createCategory(MenuCategoryRequest r){long id=insert("INSERT INTO menu_categories(code,name,type,active) VALUES(?,?,?,?)",upper(r.code()),r.name().trim(),upper(r.type()),r.active()==null||r.active());return category(id);}
    public MenuCategoryResponse category(long id){try{return jdbc.queryForObject("SELECT id,code,name,type,active FROM menu_categories WHERE id=?",(rs,row)->new MenuCategoryResponse(s(rs.getLong(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getBoolean(5)),id);}catch(EmptyResultDataAccessException e){return null;}}

    public long createItem(MenuItemRequest r){return insert("""
        INSERT INTO menu_items(code,menu_category_id,name,description,image_path,availability_override,active)
        VALUES(?,?,?,?,?,?,?)
        """,upper(r.code()),id(r.menuCategoryId()),r.name().trim(),r.description(),r.imagePath(),
        r.availabilityOverride()==null?"AUTO":r.availabilityOverride(),r.active()==null||r.active());}
    public void updateItem(long itemId,MenuItemRequest r){jdbc.update("""
        UPDATE menu_items SET code=?,menu_category_id=?,name=?,description=?,image_path=?,
        availability_override=?,active=?,version=version+1 WHERE id=?
        """,upper(r.code()),id(r.menuCategoryId()),r.name().trim(),r.description(),r.imagePath(),
        r.availabilityOverride()==null?"AUTO":r.availabilityOverride(),r.active()==null||r.active(),itemId);}
    public void availability(long itemId,String value){jdbc.update("UPDATE menu_items SET availability_override=?,version=version+1 WHERE id=?",value,itemId);}
    public ItemBase itemBase(long id){try{return jdbc.queryForObject("""
        SELECT i.id,i.code,i.name,i.description,i.image_path,c.type,i.active,i.availability_override,c.id
        FROM menu_items i JOIN menu_categories c ON c.id=i.menu_category_id WHERE i.id=?
        """,(rs,row)->new ItemBase(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),
        rs.getString(6),rs.getBoolean(7),rs.getString(8),rs.getLong(9)),id);}catch(EmptyResultDataAccessException e){return null;}}
    public Page<Long> itemIds(String type,Pageable p){String where=type==null?"":" WHERE c.type=?";Object[] filter=type==null?new Object[]{}:new Object[]{type};long total=jdbc.queryForObject("SELECT COUNT(*) FROM menu_items i JOIN menu_categories c ON c.id=i.menu_category_id"+where,Long.class,filter);String sql="SELECT i.id FROM menu_items i JOIN menu_categories c ON c.id=i.menu_category_id"+where+" ORDER BY c.type,i.name LIMIT ? OFFSET ?";Object[] args=type==null?new Object[]{p.getPageSize(),p.getOffset()}:new Object[]{type,p.getPageSize(),p.getOffset()};return new PageImpl<>(jdbc.query(sql,(rs,row)->rs.getLong(1),args),p,total);}
    public List<Long> allItemIds(String type){return jdbc.query("SELECT i.id FROM menu_items i JOIN menu_categories c ON c.id=i.menu_category_id WHERE c.type=? ORDER BY i.name",(rs,row)->rs.getLong(1),type);}

    public void addPrice(long itemId,MenuPriceInput price,long actorId,Instant now){Long pdv=price.salesPointId()==null?null:id(price.salesPointId());Instant from=price.validFrom()==null?now:price.validFrom();if(pdv==null)jdbc.update("UPDATE menu_item_prices SET valid_to=? WHERE menu_item_id=? AND sales_point_id IS NULL AND currency_code=? AND valid_to IS NULL",Timestamp.from(from),itemId,price.currencyCode());else jdbc.update("UPDATE menu_item_prices SET valid_to=? WHERE menu_item_id=? AND sales_point_id=? AND currency_code=? AND valid_to IS NULL",Timestamp.from(from),itemId,pdv,price.currencyCode());insert("INSERT INTO menu_item_prices(menu_item_id,sales_point_id,currency_code,amount,valid_from,created_by) VALUES(?,?,?,?,?,?)",itemId,pdv,price.currencyCode(),price.amount(),Timestamp.from(from),actorId);}
    public Instant latestPriceStart(long itemId,String salesPointId,String currency){Long pdv=salesPointId==null?null:id(salesPointId);try{Object value=pdv==null?jdbc.queryForObject("SELECT MAX(valid_from) FROM menu_item_prices WHERE menu_item_id=? AND sales_point_id IS NULL AND currency_code=?",Object.class,itemId,currency):jdbc.queryForObject("SELECT MAX(valid_from) FROM menu_item_prices WHERE menu_item_id=? AND sales_point_id=? AND currency_code=?",Object.class,itemId,pdv,currency);return value==null?null:instant(value);}catch(EmptyResultDataAccessException e){return null;}}
    public List<MenuPriceResponse> currentPrices(long itemId){return jdbc.query("SELECT id,sales_point_id,currency_code,amount,valid_from,valid_to FROM menu_item_prices WHERE menu_item_id=? AND valid_from<=CURRENT_TIMESTAMP(6) AND(valid_to IS NULL OR valid_to>CURRENT_TIMESTAMP(6)) ORDER BY currency_code,sales_point_id",(rs,row)->new MenuPriceResponse(s(rs.getLong(1)),rs.getObject(2)==null?null:s(rs.getLong(2)),rs.getString(3),rs.getBigDecimal(4),instant(rs.getObject(5)),instant(rs.getObject(6))),itemId);}
    public List<MenuPriceResponse> priceHistory(long itemId){return jdbc.query("SELECT id,sales_point_id,currency_code,amount,valid_from,valid_to FROM menu_item_prices WHERE menu_item_id=? ORDER BY valid_from DESC",(rs,row)->new MenuPriceResponse(s(rs.getLong(1)),rs.getObject(2)==null?null:s(rs.getLong(2)),rs.getString(3),rs.getBigDecimal(4),instant(rs.getObject(5)),instant(rs.getObject(6))),itemId);}
    public BigDecimal currentPrice(long itemId,long salesPointId,String currency,Instant at){try{return jdbc.queryForObject("""
        SELECT amount FROM menu_item_prices WHERE menu_item_id=? AND currency_code=?
        AND valid_from<=? AND(valid_to IS NULL OR valid_to>?) AND(sales_point_id=? OR sales_point_id IS NULL)
        ORDER BY CASE WHEN sales_point_id=? THEN 0 ELSE 1 END,valid_from DESC LIMIT 1
        """,BigDecimal.class,itemId,currency,Timestamp.from(at),Timestamp.from(at),salesPointId,salesPointId);}catch(EmptyResultDataAccessException e){return null;}}

    public void replaceOptions(long itemId,List<MenuOptionInput> options){jdbc.update("UPDATE menu_item_options SET active=FALSE WHERE menu_item_id=?",itemId);for(MenuOptionInput option:options){int changed=jdbc.update("UPDATE menu_item_options SET label=?,price_delta=?,active=? WHERE menu_item_id=? AND code=?",option.label().trim(),option.priceDelta(),option.active()==null||option.active(),itemId,upper(option.code()));if(changed==0)insert("INSERT INTO menu_item_options(menu_item_id,code,label,price_delta,active) VALUES(?,?,?,?,?)",itemId,upper(option.code()),option.label().trim(),option.priceDelta(),option.active()==null||option.active());}}
    public List<MenuOptionResponse> options(long itemId,boolean activeOnly){return jdbc.query("SELECT id,code,label,price_delta,active FROM menu_item_options WHERE menu_item_id=?"+(activeOnly?" AND active=TRUE":"")+" ORDER BY label",(rs,row)->new MenuOptionResponse(s(rs.getLong(1)),rs.getString(2),rs.getString(3),rs.getBigDecimal(4),rs.getBoolean(5)),itemId);}
    public List<OptionSnapshot> optionSnapshots(long itemId,List<Long> ids){if(ids.isEmpty())return List.of();String placeholders=String.join(",",java.util.Collections.nCopies(ids.size(),"?"));java.util.ArrayList<Object> args=new java.util.ArrayList<>();args.add(itemId);args.addAll(ids);return jdbc.query("SELECT id,label,price_delta FROM menu_item_options WHERE menu_item_id=? AND active=TRUE AND id IN("+placeholders+") ORDER BY id",(rs,row)->new OptionSnapshot(rs.getLong(1),rs.getString(2),rs.getBigDecimal(3)),args.toArray());}

    public void replaceStockLink(long itemId,DrinkStockLinkInput link){jdbc.update("DELETE FROM menu_item_stock_links WHERE menu_item_id=?",itemId);if(link!=null)jdbc.update("INSERT INTO menu_item_stock_links(menu_item_id,product_id,bottles_per_item) VALUES(?,?,?)",itemId,id(link.productId()),link.bottlesPerItem());}
    public DrinkStockLinkResponse stockLink(long itemId){try{return jdbc.queryForObject("SELECT l.product_id,p.name,l.bottles_per_item FROM menu_item_stock_links l JOIN products p ON p.id=l.product_id WHERE l.menu_item_id=?",(rs,row)->new DrinkStockLinkResponse(s(rs.getLong(1)),rs.getString(2),rs.getBigDecimal(3)),itemId);}catch(EmptyResultDataAccessException e){return null;}}
    public boolean bottleDrinkProduct(long productId){Integer value=jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM products p JOIN product_categories c ON c.id=p.category_id JOIN units u ON u.id=p.base_unit_id WHERE p.id=? AND p.active=TRUE AND c.code='DRINK' AND u.code='BOTTLE')",Integer.class,productId);return value!=null&&value==1;}
    public boolean available(long itemId,String type,Long salesPointId){ItemBase base=itemBase(itemId);if(base==null||!base.active()||"UNAVAILABLE".equals(base.availabilityOverride()))return false;if("FOOD".equals(type))return true;if(salesPointId==null)return false;BigDecimal value=jdbc.queryForObject("SELECT COALESCE(SUM(b.on_hand_bottles-b.reserved_bottles),0) FROM menu_item_stock_links l JOIN freezers f ON f.sales_point_id=? AND f.active=TRUE LEFT JOIN freezer_stock_balances b ON b.freezer_id=f.id AND b.product_id=l.product_id WHERE l.menu_item_id=?",BigDecimal.class,salesPointId,itemId);DrinkStockLinkResponse link=stockLink(itemId);return link!=null&&value!=null&&value.compareTo(link.bottlesPerItem())>=0;}
    public String defaultCurrency(){return jdbc.queryForObject("SELECT setting_value FROM app_settings WHERE setting_key='defaultCurrency'",String.class);}

    private long insert(String sql,Object...values){var key=new GeneratedKeyHolder();jdbc.update(c->{PreparedStatement ps=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<values.length;i++)ps.setObject(i+1,values[i]);return ps;},key);if(key.getKey()==null)throw new IllegalStateException("Identifiant SQL non généré");return key.getKey().longValue();}
    private static String upper(String v){return v.trim().toUpperCase(java.util.Locale.ROOT);}private static long id(String v){try{return Long.parseLong(v);}catch(Exception e){throw new IllegalArgumentException("Identifiant invalide");}}private static String s(long v){return Long.toString(v);}private static Instant instant(Object v){if(v==null)return null;if(v instanceof Timestamp t)return t.toInstant();if(v instanceof LocalDateTime l)return l.toInstant(ZoneOffset.UTC);throw new IllegalArgumentException("Date SQL inattendue");}
    public record ItemBase(long id,String code,String name,String description,String imagePath,String type,boolean active,String availabilityOverride,long categoryId){}
    public record OptionSnapshot(long id,String label,BigDecimal priceDelta){}
}
