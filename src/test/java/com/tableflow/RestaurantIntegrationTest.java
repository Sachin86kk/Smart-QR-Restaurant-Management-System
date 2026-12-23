package com.tableflow;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.concurrent.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class RestaurantIntegrationTest {
 @Autowired RestaurantService svc;
 @Autowired ObjectMapper json;
 JsonNode j(String s)throws Exception{return json.readTree(s);}
 String login(String role)throws Exception{return "Bearer "+svc.login(j("{\"role\":\""+role+"\",\"password\":\"test-"+role+"-password\"}")).get("token");}
 @Test void exclusiveOrderAndRelease()throws Exception{
  String a=login("admin"),k=login("kitchen"),w=login("waiter");
  var tables=(List<Map<String,Object>>)svc.staff(a).get("tables");
  var t=tables.getFirst();long tid=((Number)t.get("id")).longValue();String qr=(String)t.get("token");
  String g1=(String)svc.join(qr,"").get("guest"),g2=(String)svc.join(qr,"").get("guest");
  var menu=(List<Map<String,Object>>)svc.customer(g1).get("menu");
  long mid=((Number)menu.getFirst().get("id")).longValue();
  var body=j("{\"request_id\":\"race\",\"items\":[{\"id\":"+mid+",\"qty\":1}]}");
  record Result(String guest,Long id,int status){}
  try(var ex=Executors.newFixedThreadPool(2)){
   Callable<Result> c1=()->{try{return new Result(g1,((Number)svc.order(g1,body).get("id")).longValue(),200);}catch(ApiException e){return new Result(g1,null,e.status);}};
   Callable<Result> c2=()->{try{return new Result(g2,((Number)svc.order(g2,body).get("id")).longValue(),200);}catch(ApiException e){return new Result(g2,null,e.status);}};
   var futures=ex.invokeAll(List.of(c1,c2));var x=futures.get(0).get();var y=futures.get(1).get();
   assertEquals(Set.of(200,423),Set.of(x.status,y.status));var winner=x.status==200?x:y;var loser=x.status==423?x:y;
   assertEquals(winner.id,svc.order(winner.guest,body).get("id"));
   assertEquals(423,assertThrows(ApiException.class,()->svc.customer(loser.guest)).status);
   assertEquals(423,assertThrows(ApiException.class,()->svc.join(qr,"")).status);
   assertEquals(409,assertThrows(ApiException.class,()->svc.release(a,tid)).status);
   svc.orderStatus(k,winner.id,j("{\"status\":\"Preparing\"}"));svc.orderStatus(k,winner.id,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,winner.id,j("{\"status\":\"Served\"}"));
   long cid=((Number)svc.call(winner.guest,j("{\"kind\":\"Water\"}")).get("id")).longValue();assertEquals(409,assertThrows(ApiException.class,()->svc.release(a,tid)).status);svc.callStatus(w,cid,j("{\"status\":\"Acknowledged\"}"));svc.callStatus(w,cid,j("{\"status\":\"Done\"}"));
   svc.release(a,tid);assertEquals(401,assertThrows(ApiException.class,()->svc.customer(winner.guest)).status);assertNotEquals(winner.guest,svc.join(qr,"").get("guest"));
  }
 }
}
