package com.tableflow;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import static com.tableflow.SessionSecurity.*;
@Service
public class DailyReportService {
 private final RestaurantRepository db;private final SessionSecurity sec;
 private static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
 DailyReportService(RestaurantRepository db,SessionSecurity sec){this.db=db;this.sec=sec;}
 @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
 public Map<String,Object> report(String auth,String date){
  sec.staff(auth,"admin");LocalDate today=LocalDate.now(ZONE),day;
  try{day=date==null||date.isBlank()?today:LocalDate.parse(date);if(day.isAfter(today)||day.getYear()<1900)throw new IllegalArgumentException();}catch(RuntimeException e){throw fail(400,"Select a valid past or current date");}
  long start=day.atStartOfDay(ZONE).toEpochSecond(),end=day.plusDays(1).atStartOfDay(ZONE).toEpochSecond();
  var orders=db.rows("SELECT o.id,o.parent_order_id,o.table_label,o.source,o.status,o.total,o.created,o.cancelled_by,o.cancel_reason,o.detached_at,o.release_reason,b.name AS branch,io.invoice_id FROM orders o JOIN restaurant_branches b ON b.id=o.branch_id LEFT JOIN invoice_orders io ON io.order_id=o.id WHERE o.created>=? AND o.created<? ORDER BY o.id",start,end);
  var lines=db.rows("SELECT i.order_id,i.name,i.qty,i.price,i.note FROM order_items i JOIN orders o ON o.id=i.order_id WHERE o.created>=? AND o.created<? ORDER BY i.order_id,i.id",start,end);
  Map<Long,List<Map<String,Object>>> items=new HashMap<>();for(var l:lines)items.computeIfAbsent(n(l,"order_id"),k->new ArrayList<>()).add(l);
  for(var o:orders)o.put("items",items.getOrDefault(n(o,"id"),List.of()));
  var payments=db.rows("SELECT p.id,p.invoice_id,p.method,p.amount,p.reference,p.created,t.label AS table_label,b.name AS branch FROM invoice_payments p JOIN invoices i ON i.id=p.invoice_id JOIN tables t ON t.id=i.table_id JOIN restaurant_branches b ON b.id=i.branch_id WHERE p.created>=? AND p.created<? ORDER BY p.created,p.id",start,end);
  var invoices=db.rows("WITH paid AS (SELECT invoice_id,COALESCE(sum(amount) FILTER(WHERE created<?),0) AS paid,COALESCE(sum(amount) FILTER(WHERE created>=? AND created<?),0) AS received_today FROM invoice_payments WHERE created<? GROUP BY invoice_id) SELECT i.id,i.created,i.subtotal,i.tax,i.total,i.discount_amount,i.discount_name,i.extra_discount_amount,i.extra_discount_bps,t.label AS table_label,b.name AS branch,COALESCE(p.paid,0) AS paid,COALESCE(p.received_today,0) AS received_today,i.total-COALESCE(p.paid,0) AS balance FROM invoices i JOIN tables t ON t.id=i.table_id JOIN restaurant_branches b ON b.id=i.branch_id LEFT JOIN paid p ON p.invoice_id=i.id WHERE i.created<? AND (i.created>=? OR COALESCE(p.received_today,0)>0 OR i.total>COALESCE(p.paid,0)) ORDER BY i.created,i.id",end,start,end,end,end,start);
  Map<String,Object> summary=new LinkedHashMap<>();
  long placed=0,cancelled=0,suborders=0,orderValue=0,cancelledValue=0,cash=0,upi=0,card=0,invoiceCount=0,billed=0,tax=0,outstanding=0,unbilled=0,discounts=0;
  Map<String,Long> status=new LinkedHashMap<>();for(String key:List.of("Received","Preparing","Ready","Served","Cancelled"))status.put(key,0L);
  for(var o:orders){placed++;String st=s(o,"status");status.merge(st,1L,Long::sum);if(o.get("parent_order_id")!=null)suborders++;if(st.equals("Cancelled")){cancelled++;cancelledValue+=n(o,"total");}else{orderValue+=n(o,"total");if(o.get("invoice_id")==null)unbilled+=n(o,"total");}}
  for(var p:payments){long amount=n(p,"amount");switch(s(p,"method")){case "CASH"->cash+=amount;case "UPI"->upi+=amount;case "CARD"->card+=amount;}}
  for(var i:invoices){if(n(i,"created")>=start){invoiceCount++;billed+=n(i,"total");tax+=n(i,"tax");discounts+=n(i,"discount_amount");}outstanding+=n(i,"balance");}
  summary.put("orders",placed);summary.put("main_orders",placed-suborders);summary.put("suborders",suborders);summary.put("cancelled",cancelled);summary.put("order_value",orderValue);summary.put("cancelled_value",cancelledValue);summary.put("unbilled_value",unbilled);summary.put("cash",cash);summary.put("upi",upi);summary.put("card",card);summary.put("collected",cash+upi+card);summary.put("payment_count",payments.size());summary.put("invoice_count",invoiceCount);summary.put("billed",billed);summary.put("tax",tax);summary.put("discounts",discounts);summary.put("outstanding",outstanding);summary.put("statuses",status);
  return Map.of("date",day.toString(),"today",today.toString(),"timezone",ZONE.getId(),"generated_at",now(),"restaurant",db.one("SELECT seller_name,gstin FROM v3_settings WHERE id=1"),"summary",summary,"orders",orders,"invoices",invoices,"payments",payments);
 }
}
