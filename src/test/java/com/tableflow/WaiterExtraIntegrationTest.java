package com.tableflow;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class WaiterExtraIntegrationTest {
 @Autowired RestaurantService orders; @Autowired WaiterExtraService extras; @Autowired V3Service pos; @Autowired RestaurantRepository db; @Autowired ObjectMapper json;
 JsonNode j(String s)throws Exception{return json.readTree(s);}
 String login(String role)throws Exception{return "Bearer "+orders.login(j("{\"role\":\""+role+"\",\"password\":\"test-"+role+"-password\"}")).get("token");}
 long id(Map<String,Object> r){return ((Number)r.get("id")).longValue();}
 long amount(Map<String,Object> r,String field){return ((Number)r.get(field)).longValue();}
 void serve(String k,String w,long id)throws Exception{orders.orderStatus(k,id,j("{\"status\":\"Preparing\"}"));orders.orderStatus(k,id,j("{\"status\":\"Ready\"}"));orders.orderStatus(w,id,j("{\"status\":\"Served\"}"));}
 @Test void waiterMenuAndCustomExtrasAndBill()throws Exception{
 String a=login("admin"),k=login("kitchen"),w=login("waiter");var tables=(List<Map<String,Object>>)orders.staff(a).get("tables");var t=tables.get(2);long tid=id(t);String qr=(String)t.get("token"),g=(String)orders.join(qr,"").get("guest");
 var menu=(List<Map<String,Object>>)orders.customer(g).get("menu");long mid=id(menu.getFirst()),price=amount(menu.getFirst(),"price");
 long root=id(orders.order(g,j("{\"request_id\":\"root-test\",\"items\":[{\"id\":"+mid+",\"qty\":1}]}")));serve(k,w,root);
 var pending=j("{\"request_id\":\"custom-test\",\"name\":\"Special off-menu item\",\"qty\":2}");
 assertEquals(403,assertThrows(ApiException.class,()->extras.add(k,root,pending)).status);
 var draft=extras.add(w,root,pending);long eid=id(draft);assertEquals("Pending",draft.get("status"));assertNull(draft.get("order_id"));assertEquals(eid,id(extras.add(w,root,pending)));
 assertEquals(1,((List<?>)orders.customer(g).get("pending_extras")).size());
 assertEquals(409,assertThrows(ApiException.class,()->pos.invoice(a,tid)).status);
 assertEquals(409,assertThrows(ApiException.class,()->orders.release(a,tid)).status);
 var menuBody=j("{\"request_id\":\"menu-extra\",\"menu_id\":"+mid+",\"qty\":1}");
 long menuOrder=amount(extras.add(w,root,menuBody),"order_id");assertEquals(menuOrder,amount(extras.add(w,root,menuBody),"order_id"));
 assertEquals(root,amount(db.one("SELECT parent_order_id FROM orders WHERE id=?",menuOrder),"parent_order_id"));
 assertNotNull(db.one("SELECT order_id FROM stock_usage WHERE order_id=? LIMIT 1",menuOrder));
 long customOrder=amount(extras.confirm(w,eid,j("{\"price\":7500}")),"order_id");assertEquals(customOrder,amount(extras.confirm(w,eid,j("{\"price\":7500}")),"order_id"));
 assertEquals("WAITER",db.one("SELECT source FROM orders WHERE id=?",customOrder).get("source"));
 assertNull(db.one("SELECT order_id FROM stock_usage WHERE order_id=?",customOrder));
 assertEquals(0,((List<?>)orders.customer(g).get("pending_extras")).size());assertEquals(3,((List<?>)orders.customer(g).get("orders")).size());
 assertEquals(423,assertThrows(ApiException.class,()->orders.join(qr,"")).status);
 serve(k,w,menuOrder);serve(k,w,customOrder);
 long bill=id(pos.invoice(a,tid));var invoice=pos.bill(a,bill);assertEquals(2*price+15000,amount(invoice,"subtotal"));
 assertEquals(3,((List<?>)invoice.get("items")).size());assertEquals(409,assertThrows(ApiException.class,()->extras.add(w,root,j("{\"request_id\":\"late\",\"name\":\"Late item\",\"qty\":1}"))).status);
 pos.pay(w,bill,j("{\"method\":\"CASH\",\"amount\":"+amount(invoice,"total")+",\"request_id\":\"extras-test-paid\"}"));
 assertNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));String next=(String)orders.join(qr,"").get("guest");assertNotEquals(g,next);assertEquals(409,assertThrows(ApiException.class,()->extras.add(w,root,pending)).status);
 }
}
