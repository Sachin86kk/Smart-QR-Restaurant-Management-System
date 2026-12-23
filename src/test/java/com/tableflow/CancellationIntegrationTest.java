package com.tableflow;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class CancellationIntegrationTest {
 @Autowired RestaurantService svc; @Autowired V3Service pos; @Autowired RestaurantRepository db; @Autowired ObjectMapper json;
 JsonNode j(String s)throws Exception{return json.readTree(s);}
 String login(String role)throws Exception{return "Bearer "+svc.login(j("{\"role\":\""+role+"\",\"password\":\"test-"+role+"-password\"}")).get("token");}
 long n(Map<String,Object> r,String k){return ((Number)r.get(k)).longValue();}
 long order(String g,long mid,String request)throws Exception{return n(svc.order(g,j("{\"request_id\":\""+request+"\",\"items\":[{\"id\":"+mid+",\"qty\":1}]}")),"id");}
 @Test void cancelBeforePrepAndManualRelease()throws Exception{
 String a=login("admin"),k=login("kitchen"),w=login("waiter");
 var tables=(List<Map<String,Object>>)svc.staff(a).get("tables");
 var t=tables.get(3);long tid=n(t,"id");String qr=(String)t.get("token");
 String g=(String)svc.join(qr,"").get("guest"), other=(String)svc.join(qr,"").get("guest");
 var menu=(List<Map<String,Object>>)svc.customer(g).get("menu");long mid=n(menu.getFirst(),"id");
 long iid=n(db.one("SELECT ingredient_id FROM recipes WHERE menu_id=? ORDER BY ingredient_id LIMIT 1",mid),"ingredient_id");
 BigDecimal initial=new BigDecimal(db.one("SELECT stock FROM ingredients WHERE id=?",iid).get("stock").toString());
 long one=order(g,mid,"cancel-one");
 assertEquals(409,assertThrows(ApiException.class,()->svc.releaseSettled(w,tid)).status);
 assertEquals(423,assertThrows(ApiException.class,()->svc.customerCancel(other,one,j("{}"))).status);
 svc.customerCancel(g,one,j("{\"reason\":\"Urgent departure\"}"));
 svc.customerCancel(g,one,j("{}"));
 assertEquals(0,initial.compareTo(new BigDecimal(db.one("SELECT stock FROM ingredients WHERE id=?",iid).get("stock").toString())));
 assertEquals("customer",db.one("SELECT cancelled_by FROM orders WHERE id=?",one).get("cancelled_by"));
 long two=order(g,mid,"cancel-two");
 svc.orderStatus(k,two,j("{\"status\":\"Cancelled\"}"));
 assertEquals("kitchen",db.one("SELECT cancelled_by FROM orders WHERE id=?",two).get("cancelled_by"));
 long three=order(g,mid,"cancel-three");
 svc.orderStatus(a,three,j("{\"status\":\"Cancelled\"}"));
 assertEquals(0,initial.compareTo(new BigDecimal(db.one("SELECT stock FROM ingredients WHERE id=?",iid).get("stock").toString())));
 long four=order(g,mid,"prepare-four");
 long item=n(db.one("SELECT id FROM order_items WHERE order_id=?",four),"id");
 pos.itemStatus(k,item,j("{\"status\":\"Preparing\"}"));
 assertEquals(409,assertThrows(ApiException.class,()->svc.customerCancel(g,four,j("{}"))).status);
 assertEquals(409,assertThrows(ApiException.class,()->svc.orderStatus(k,four,j("{\"status\":\"Cancelled\"}"))).status);
 assertEquals(409,assertThrows(ApiException.class,()->svc.orderStatus(a,four,j("{\"status\":\"Cancelled\"}"))).status);
 pos.itemStatus(k,item,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,four,j("{\"status\":\"Served\"}"));
 assertEquals(409,assertThrows(ApiException.class,()->svc.releaseSettled(a,tid)).status);
 long bill=n(pos.invoice(a,tid),"id");var invoice=pos.bill(a,bill);assertEquals(n(menu.getFirst(),"price"),n(invoice,"subtotal"));
 pos.pay(w,bill,j("{\"method\":\"CASH\",\"amount\":"+n(invoice,"total")+",\"request_id\":\"cancel-test-paid\"}"));
 svc.releaseSettled(w,tid);
 String g2=(String)svc.join(qr,"").get("guest");long five=order(g2,mid,"cancel-only");
 svc.customerCancel(g2,five,j("{}"));svc.releaseSettled(a,tid);
 assertNotEquals(g2,svc.join(qr,"").get("guest"));
 }
}
