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
 @Autowired DiscountService discounts; @Autowired DailyReportService reports; @Autowired RestaurantService svc; @Autowired V3Service pos; @Autowired RestaurantRepository db; @Autowired ObjectMapper json;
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
 assertEquals(true,svc.customer(g).get("session_cancelled"));assertNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));
 String g2=(String)svc.join(qr,"").get("guest");long two=order(g2,mid,"cancel-two");
 svc.orderStatus(k,two,j("{\"status\":\"Cancelled\"}"));
 assertEquals("kitchen",db.one("SELECT cancelled_by FROM orders WHERE id=?",two).get("cancelled_by"));
 assertNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));String g3=(String)svc.join(qr,"").get("guest");long three=order(g3,mid,"cancel-three");
 svc.orderStatus(a,three,j("{\"status\":\"Cancelled\"}"));
 assertEquals(0,initial.compareTo(new BigDecimal(db.one("SELECT stock FROM ingredients WHERE id=?",iid).get("stock").toString())));
 String g4=(String)svc.join(qr,"").get("guest");long four=order(g4,mid,"prepare-four");
 long item=n(db.one("SELECT id FROM order_items WHERE order_id=?",four),"id");
 pos.itemStatus(k,item,j("{\"status\":\"Preparing\"}"));
 assertEquals(409,assertThrows(ApiException.class,()->svc.customerCancel(g4,four,j("{}"))).status);
 assertEquals(409,assertThrows(ApiException.class,()->svc.orderStatus(k,four,j("{\"status\":\"Cancelled\"}"))).status);
 assertEquals(409,assertThrows(ApiException.class,()->svc.orderStatus(a,four,j("{\"status\":\"Cancelled\"}"))).status);
 pos.itemStatus(k,item,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,four,j("{\"status\":\"Served\"}"));
 assertEquals(409,assertThrows(ApiException.class,()->svc.releaseSettled(a,tid)).status);
 long bill=n(pos.invoice(a,tid),"id");var invoice=pos.bill(a,bill);assertEquals(n(menu.getFirst(),"price"),n(invoice,"subtotal"));
 assertEquals(0,n(invoice,"paid"));
 svc.releaseSettled(w,tid);
 assertNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));
 assertEquals(0,n(pos.bill(a,bill),"paid"));
 pos.pay(w,bill,j("{\"method\":\"CASH\",\"amount\":"+n(invoice,"total")+",\"request_id\":\"cancel-test-paid\"}"));
 String g5=(String)svc.join(qr,"").get("guest");long five=order(g5,mid,"cancel-only");long six=order(g5,mid,"cancel-another");
 assertEquals(false,svc.customerCancel(g5,five,j("{}")).get("table_released"));
 assertNotNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));
 assertEquals(true,svc.customerCancel(g5,six,j("{}")).get("table_released"));
 assertNotEquals(g5,svc.join(qr,"").get("guest"));
 String g6=(String)svc.join(qr,"").get("guest");long seven=order(g6,mid,"pos-manual");
 assertEquals(409,assertThrows(ApiException.class,()->pos.posRelease(w,tid)).status);
 svc.orderStatus(k,seven,j("{\"status\":\"Preparing\"}"));svc.orderStatus(k,seven,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,seven,j("{\"status\":\"Served\"}"));
 long newBill=n(pos.posRelease(w,tid),"invoice_id");assertEquals(0,n(pos.bill(a,newBill),"paid"));
 assertNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));
 assertEquals(true,pos.posRelease(w,tid).get("already_available"));
 String g7=(String)svc.join(qr,"").get("guest");long eight=order(g7,mid,"pickup-override");
 svc.orderStatus(k,eight,j("{\"status\":\"Preparing\"}"));
 assertEquals(409,assertThrows(ApiException.class,()->svc.releaseSettled(a,tid)).status);
 assertEquals(403,assertThrows(ApiException.class,()->pos.posReleaseOverride(k,tid,j("{\"force\":true,\"reason\":\"Takeaway\",\"root_order_id\":"+eight+"}"))).status);
 long pickupBill=n(pos.posReleaseOverride(w,tid,j("{\"force\":true,\"reason\":\"Takeaway\",\"root_order_id\":"+eight+"}")),"invoice_id");
 assertNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));
 assertEquals("Preparing",db.one("SELECT status FROM orders WHERE id=?",eight).get("status"));
 assertNotNull(db.one("SELECT detached_at FROM orders WHERE id=?",eight).get("detached_at"));
 assertEquals(n(menu.getFirst(),"price"),n(pos.bill(a,pickupBill),"subtotal"));
 assertEquals(0,n(pos.bill(a,pickupBill),"paid"));
 String g8=(String)svc.join(qr,"").get("guest");long nine=order(g8,mid,"new-table-guest");
 assertEquals(409,assertThrows(ApiException.class,()->pos.posReleaseOverride(w,tid,j("{\"force\":true,\"reason\":\"Old request\",\"root_order_id\":"+eight+"}"))).status);
 svc.orderStatus(k,nine,j("{\"status\":\"Preparing\"}"));svc.orderStatus(k,nine,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,nine,j("{\"status\":\"Served\"}"));
 long nextBill=n(pos.invoice(a,tid),"id");assertEquals(n(menu.getFirst(),"price"),n(pos.bill(a,nextBill),"subtotal"));
 svc.releaseSettled(a,tid);
 svc.orderStatus(k,eight,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,eight,j("{\"status\":\"Served\"}"));
 var before=(Map<String,Object>)svc.staff(a).get("daily_payments");
 long yesterday=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).atStartOfDay(java.time.ZoneId.of("Asia/Kolkata")).toEpochSecond()-1;
 db.exec("UPDATE invoices SET created=? WHERE id=?",yesterday,newBill);
 long outstanding=n(pos.bill(a,newBill),"total");
 long first=outstanding/2;
 var cashBody=j("{\"method\":\"CASH\",\"amount\":"+first+",\"request_id\":\"daily-cash\"}");
 pos.pay(w,newBill,cashBody);pos.pay(w,newBill,cashBody);
 pos.pay(a,newBill,j("{\"method\":\"UPI\",\"amount\":"+(outstanding-first)+",\"reference\":\"daily-test-reference-987\",\"request_id\":\"daily-upi\"}"));
 var after=(Map<String,Object>)svc.staff(a).get("daily_payments");
 assertEquals(n(before,"total")+outstanding,n(after,"total"));
 assertEquals(n(before,"cash")+first,n(after,"cash"));
 assertEquals(n(before,"upi")+outstanding-first,n(after,"upi"));
 assertEquals(n(before,"payment_count")+2,n(after,"payment_count"));
 assertEquals("Asia/Kolkata",after.get("timezone"));
 db.exec("UPDATE invoice_payments SET created=? WHERE invoice_id=? AND request_id=?",yesterday,newBill,"daily-cash");
 var adjusted=(Map<String,Object>)svc.staff(a).get("daily_payments");
 assertEquals(n(after,"total")-first,n(adjusted,"total"));
 assertEquals(n(after,"cash")-first,n(adjusted,"cash"));
 assertEquals(n(after,"payment_count")-1,n(adjusted,"payment_count"));
 String priorDate=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(1).toString();
 var historical=(Map<String,Object>)svc.staff(a,priorDate).get("order_day");
 assertEquals(priorDate,historical.get("date"));assertTrue(n(historical,"cash")>=first);
 assertEquals(n(adjusted,"total"),n((Map<String,Object>)svc.staff(a,priorDate).get("daily_payments"),"total"));
 assertEquals(86400,n(historical,"end")-n(historical,"start"));
 assertEquals(400,assertThrows(ApiException.class,()->svc.staff(a,"invalid")).status);
 assertNull(svc.staff(k,priorDate).get("order_day"));
 var report=reports.report(a,"");
 var summary=(Map<String,Object>)report.get("summary");
 assertEquals(n(adjusted,"total"),n(summary,"collected"));
 assertEquals(n(adjusted,"cash"),n(summary,"cash"));
 assertEquals(n(adjusted,"upi"),n(summary,"upi"));
 assertEquals(n(adjusted,"payment_count"),n(summary,"payment_count"));
 var allOrders=(List<Map<String,Object>>)report.get("orders");
 assertTrue(allOrders.stream().anyMatch(o->n(o,"id")==one&&"Cancelled".equals(o.get("status"))));
 assertTrue(allOrders.stream().anyMatch(o->n(o,"id")==eight&&o.get("detached_at")!=null));
 assertTrue(allOrders.stream().anyMatch(o->n(o,"id")==nine&&!((List<?>)o.get("items")).isEmpty()));
 var ledger=(List<Map<String,Object>>)report.get("invoices");
 assertTrue(ledger.stream().anyMatch(i->n(i,"id")==newBill&&n(i,"received_today")==outstanding-first&&n(i,"balance")==0));
 assertTrue(ledger.stream().anyMatch(i->n(i,"id")==pickupBill&&n(i,"balance")>0));
 var historicalReport=reports.report(a,priorDate);
 assertEquals(n(historical,"total"),n((Map<String,Object>)historicalReport.get("summary"),"collected"));
 assertEquals(403,assertThrows(ApiException.class,()->reports.report(w,"")).status);
 assertEquals(400,assertThrows(ApiException.class,()->reports.report(a,"bad")).status);
 try(var pdf=org.apache.pdfbox.Loader.loadPDF(DailyReportPdf.render(report))){
  String body=new org.apache.pdfbox.text.PDFTextStripper().getText(pdf);
  assertTrue(body.contains("Daily operations & payment report"));
  assertTrue(body.contains("Payment transaction history"));
  assertTrue(body.contains("Invoice and outstanding ledger"));
  assertTrue(body.contains("daily-test-reference-987"));
 }
 // Configurable offer and additional percentage on the remaining pre-tax subtotal.
 var offerBody=j("{\"name\":\"Test ten percent\",\"kind\":\"PERCENT\",\"value\":1000,\"min_subtotal\":0,\"max_discount\":0,\"active\":true}");
 assertEquals(403,assertThrows(ApiException.class,()->discounts.save(w,0,offerBody)).status);
 long offer=n(discounts.save(a,0,offerBody),"id");
 String g9=(String)svc.join(qr,"").get("guest");
 discounts.selectGuest(g9,j("{\"offer_id\":"+offer+"}"));
 long ten=order(g9,mid,"discount-test");
 var selected=(Map<String,Object>)svc.customer(g9).get("discount_selection");assertEquals(offer,n(selected,"offer_id"));
 // Editing or disabling an offer must not change a customer's selected terms.
 discounts.save(a,offer,j("{\"name\":\"Test ten percent\",\"kind\":\"PERCENT\",\"value\":2000,\"min_subtotal\":0,\"max_discount\":0,\"active\":false}"));
 assertEquals(1000,n((Map<String,Object>)svc.customer(g9).get("discount_selection"),"value"));
 assertEquals(409,assertThrows(ApiException.class,()->pos.invoicePreview(a,tid)).status);
 svc.orderStatus(k,ten,j("{\"status\":\"Preparing\"}"));svc.orderStatus(k,ten,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,ten,j("{\"status\":\"Served\"}"));
 var quote=pos.invoicePreview(a,tid);long sub=n(quote,"subtotal"),saved=n(quote,"offer_discount");
 assertEquals(Math.round(sub/10.0),saved);
 var req=json.createObjectNode();req.put("extra_discount_bps",500);req.put("root_order_id",n(quote,"root_order_id"));req.put("subtotal",sub);req.put("offer_discount",saved);req.put("offer_id",offer);req.put("tax_bps",n(quote,"tax_bps"));req.set("order_ids",json.valueToTree(quote.get("order_ids")));
 req.put("extra_discount_bps",10000);assertEquals(400,assertThrows(ApiException.class,()->pos.invoiceWithDiscount(a,tid,req)).status);
 req.put("extra_discount_bps",500);req.put("subtotal",sub+1);assertEquals(409,assertThrows(ApiException.class,()->pos.invoiceWithDiscount(a,tid,req)).status);req.put("subtotal",sub);
 long discountedBill=n(pos.invoiceWithDiscount(a,tid,req),"id");var finalBill=pos.bill(a,discountedBill);long extra=Math.round((sub-saved)*.05);
 assertEquals(extra,n(finalBill,"extra_discount_amount"));assertEquals(saved+extra,n(finalBill,"discount_amount"));assertEquals(500,n(finalBill,"extra_discount_bps"));assertEquals(sub-saved-extra+n(finalBill,"tax"),n(finalBill,"total"));
 assertEquals("admin",finalBill.get("extra_discount_by"));
 assertEquals(discountedBill,n(pos.invoiceWithDiscount(a,tid,req),"id"));
 assertEquals(409,assertThrows(ApiException.class,()->discounts.selectGuest(g9,j("{\"offer_id\":0}"))).status);
 assertEquals(saved+extra,n(pos.guestBill(g9),"discount_amount"));
 assertTrue(n((Map<String,Object>)reports.report(a,"").get("summary"),"discounts")>=saved+extra);
 svc.releaseSettled(a,tid);
 assertNull(db.one("SELECT guest FROM dining_discounts WHERE guest=?",g9));
 String g10=(String)svc.join(qr,"").get("guest");assertEquals(409,assertThrows(ApiException.class,()->discounts.selectGuest(g10,j("{\"offer_id\":"+offer+"}"))).status);
 assertTrue(((Map<?,?>)svc.customer(g10).get("discount_selection")).isEmpty());
 long voucher=n(discounts.save(a,0,j("{\"name\":\"Private voucher\",\"kind\":\"PERCENT\",\"value\":1000,\"min_subtotal\":0,\"max_discount\":0,\"active\":true,\"voucher_code\":\"Welcome10\"}")),"id");
 assertFalse(((List<Map<String,Object>>)svc.customer(g10).get("discounts")).stream().anyMatch(o->n(o,"id")==voucher));
 assertEquals(409,assertThrows(ApiException.class,()->discounts.selectGuest(g10,j("{\"offer_id\":"+voucher+"}"))).status);
 assertEquals(409,assertThrows(ApiException.class,()->discounts.selectGuest(g10,j("{\"voucher_code\":\"WRONG\"}"))).status);
 discounts.selectGuest(g10,j("{\"voucher_code\":\"welcome10\"}"));
 assertEquals("WELCOME10",((Map<?,?>)svc.customer(g10).get("discount_selection")).get("voucher_code"));
 long ticket=order(g10,mid,"voucher-paid-session");
 svc.orderStatus(k,ticket,j("{\"status\":\"Preparing\"}"));svc.orderStatus(k,ticket,j("{\"status\":\"Ready\"}"));svc.orderStatus(w,ticket,j("{\"status\":\"Served\"}"));
 long voucherBill=n(pos.invoice(a,tid),"id");var vb=pos.bill(a,voucherBill);assertEquals("WELCOME10",vb.get("voucher_code"));assertEquals(Math.round(n(vb,"subtotal")*.1),n(vb,"discount_amount"));
 long totalDue=n(vb,"total"),partial=totalDue/2;
 assertEquals(false,pos.pay(w,voucherBill,j("{\"method\":\"CASH\",\"amount\":"+partial+",\"request_id\":\"voucher-partial\"}")).get("table_released"));
 assertNotNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));
 var finalPayment=j("{\"method\":\"CASH\",\"amount\":"+(totalDue-partial)+",\"request_id\":\"voucher-final\"}");
 assertEquals(true,pos.pay(w,voucherBill,finalPayment).get("table_released"));
 assertNull(db.one("SELECT table_id FROM table_locks WHERE table_id=?",tid));
 var completed=svc.customer(g10);assertEquals(true,completed.get("session_completed"));assertEquals(totalDue,n((Map<String,Object>)completed.get("receipt"),"paid"));assertEquals(2,((List<?>)pos.guestBill(g10).get("payments")).size());
 assertEquals(401,assertThrows(ApiException.class,()->order(g10,mid,"closed-guest-order")).status);
 String g11=(String)svc.join(qr,"").get("guest");long newTicket=order(g11,mid,"new-guest-after-payment");
 assertEquals(false,pos.pay(w,voucherBill,finalPayment).get("table_released"));assertEquals(g11,db.one("SELECT guest_token FROM table_locks WHERE table_id=?",tid).get("guest_token"));
 assertEquals(voucherBill,n(pos.guestBill(g10),"id"));assertEquals(404,assertThrows(ApiException.class,()->pos.guestBill(g11)).status);
 svc.customerCancel(g11,newTicket,j("{}"));

 assertEquals(0,DiscountService.amount(Map.of("kind","FIXED","value",5000,"min_subtotal",10000,"max_discount",0),9999));
 assertEquals(2000,DiscountService.amount(Map.of("kind","FIXED","value",5000,"min_subtotal",0,"max_discount",2000),10000));




 }
}
