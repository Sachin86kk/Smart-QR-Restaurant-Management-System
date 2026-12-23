package com.tableflow;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.Map;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class V3IntegrationTest {
 @Autowired RestaurantService old;
 @Autowired V3Service v3;
 @Autowired ObjectMapper json;
 @Autowired RestaurantRepository db;
 JsonNode j(String s)throws Exception{return json.readTree(s);}
 String login(String r)throws Exception{return "Bearer "+old.login(j("{\"role\":\""+r+"\",\"password\":\"test-"+r+"-password\"}")).get("token");}
 @Test void activateTrackBillSplitAndReward()throws Exception{
 String a=login("admin"),k=login("kitchen"),w=login("waiter");
 var tables=(List<Map<String,Object>>)old.staff(a).get("tables");var t=tables.get(1);
 long tid=((Number)t.get("id")).longValue();String qr=(String)t.get("token");
 String stale=(String)old.join(qr,"").get("guest");var act=v3.activate(w,tid);
 assertEquals(428,assertThrows(ApiException.class,()->old.join(qr,"")).status);
 assertEquals(401,assertThrows(ApiException.class,()->old.customer(stale)).status);
 assertEquals(403,assertThrows(ApiException.class,()->v3.join(qr,j("{\"code\":\"invalid\"}"))).status);
 String g=(String)v3.join(qr,j("{\"code\":\""+act.get("code")+"\"}")).get("guest");
 assertEquals(423,assertThrows(ApiException.class,()->old.join(qr,"")).status);
 var menu=(List<Map<String,Object>>)old.customer(g).get("menu");long mid=((Number)menu.getFirst().get("id")).longValue();
 long oid=((Number)old.order(g,j("{\"request_id\":\"v3-order\",\"items\":[{\"id\":"+mid+",\"qty\":1}]}")).get("id")).longValue();
 long item=((Number)db.one("SELECT id FROM order_items WHERE order_id=?",oid).get("id")).longValue();
 v3.itemStatus(k,item,j("{\"status\":\"Preparing\"}"));v3.itemStatus(k,item,j("{\"status\":\"Ready\"}"));
 old.orderStatus(w,oid,j("{\"status\":\"Served\"}"));
 long iid=((Number)v3.invoice(a,tid).get("id")).longValue();long total=((Number)v3.bill(a,iid).get("total")).longValue();
 assertEquals(409,assertThrows(ApiException.class,()->old.release(a,tid)).status);
 assertEquals(403,assertThrows(ApiException.class,()->v3.pay(k,iid,j("{\"method\":\"CASH\",\"amount\":1,\"request_id\":\"forbidden\"}"))).status);
 v3.pay(w,iid,j("{\"method\":\"CASH\",\"amount\":100,\"request_id\":\"cash\"}"));
 v3.pay(w,iid,j("{\"method\":\"UPI\",\"amount\":"+(total-100)+",\"reference\":\"fixture-upi-123\",\"request_id\":\"upi\"}"));
 assertEquals(total,((Number)v3.guestBill(g).get("paid")).longValue());
 assertNotNull(v3.loyalty(g,j("{}")).get("code"));
 assertEquals(409,assertThrows(ApiException.class,()->v3.loyalty(g,j("{}"))).status);
 old.release(a,tid);
 assertEquals(428,assertThrows(ApiException.class,()->old.join(qr,"")).status);
 }
}
