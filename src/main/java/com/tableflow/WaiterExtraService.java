package com.tableflow;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.tableflow.SessionSecurity.*;
import static com.tableflow.V3Service.*;
@Service @Transactional
public class WaiterExtraService {
 private final RestaurantRepository db; private final SessionSecurity sec; private final RestaurantService orders; private final ObjectMapper json;
 WaiterExtraService(RestaurantRepository db,SessionSecurity sec,RestaurantService orders,ObjectMapper json){this.db=db;this.sec=sec;this.orders=orders;this.json=json;}
 private Map<String,Object> requireRow(String sql,Object... args){var r=db.one(sql,args);if(r==null)throw fail(404,"Order or item not found");return r;}
 private Map<String,Object> session(long root){var p=requireRow("SELECT * FROM orders WHERE id=?",root);long tid=n(p,"table_id");String g=s(p,"guest");var owner=sec.owner(tid);if(owner==null||!eq(s(owner,"guest_token"),g))throw fail(409,"This dining session has ended");var first=requireRow("SELECT min(id) AS id FROM orders WHERE table_id=? AND guest=?",tid,g);if(n(first,"id")!=root)throw fail(409,"Select the main dining order");if(db.one("SELECT id FROM invoices WHERE table_id=? AND guest=?",tid,g)!=null)throw fail(409,"Final bill already generated; contact admin before adding items");sec.guest(g);return p;}
 private Map<String,Object> response(Map<String,Object> row){Map<String,Object> out=new LinkedHashMap<>();out.put("id",row.get("id"));out.put("status",row.get("status"));out.put("order_id",row.get("order_id"));return out;}
 private Map<String,Object> extra(long id){return requireRow("SELECT * FROM waiter_extras WHERE id=?",id);}
 public Map<String,Object> add(String auth,long root,JsonNode d){db.lockWrites();sec.staff(auth,"admin","waiter");
 String rid=txt(d,"request_id",100);var p=session(root);var existing=db.one("SELECT * FROM waiter_extras WHERE parent_order_id=? AND request_id=?",root,rid);if(existing!=null)return response(existing);
 long quantity=num(d,"qty",1,50);String note=opt(d,"note",200);Long mid=null;Integer price=null;String name;
 if(d.hasNonNull("menu_id")){mid=num(d,"menu_id",1,Long.MAX_VALUE);var m=requireRow("SELECT * FROM menu WHERE id=? AND active=1",mid);name=s(m,"name");price=Math.toIntExact(n(m,"price"));}
 else{name=txt(d,"name",120);if(d.hasNonNull("price"))price=(int)num(d,"price",0,10000000);}
 var staff=db.one("SELECT staff_id FROM staff_session_identity WHERE token=?",sec.bearer(auth));
 long id=db.id("INSERT INTO waiter_extras(parent_order_id,table_id,guest,request_id,menu_id,name,qty,note,price,status,created,updated,staff_id) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",root,p.get("table_id"),p.get("guest"),rid,mid,name,quantity,note,price,"Pending",now(),now(),staff==null?null:staff.get("staff_id"));
 if(price!=null)return place(id,price);return response(extra(id));}
 public Map<String,Object> confirm(String auth,long id,JsonNode d){db.lockWrites();sec.staff(auth,"admin","waiter");var row=extra(id);session(n(row,"parent_order_id"));if(s(row,"status").equals("Placed"))return response(row);if(!s(row,"status").equals("Pending"))throw fail(409,"Item no longer pending");if(row.get("menu_id")!=null)throw fail(409,"Menu price is set by catalogue");return place(id,(int)num(d,"price",0,10000000));}
 public Map<String,Object> cancel(String auth,long id){db.lockWrites();sec.staff(auth,"admin","waiter");var row=extra(id);session(n(row,"parent_order_id"));if(!s(row,"status").equals("Pending"))throw fail(409,"Only unpriced items can be removed here");db.exec("UPDATE waiter_extras SET status='Cancelled',updated=? WHERE id=?",now(),id);return response(extra(id));}
 private Map<String,Object> place(long id,int price){var r=extra(id);var p=session(n(r,"parent_order_id"));String guest=s(r,"guest"),rid="waiter-extra-"+token();long qty=n(r,"qty"),oid;
 if(r.get("menu_id")!=null){var body=json.createObjectNode();body.put("request_id",rid);var line=body.putArray("items").addObject();line.put("id",n(r,"menu_id"));line.put("qty",qty);line.put("note",s(r,"note"));oid=n(orders.order(guest,body),"id");}
 else{oid=db.id("INSERT INTO orders(table_id,table_label,guest,request_id,status,total,note,created,updated,branch_id) VALUES(?,?,?,?,?,?,?,?,?,?)",r.get("table_id"),p.get("table_label"),guest,rid,"Received",qty*price,"",now(),now(),p.get("branch_id"));db.exec("INSERT INTO order_items(order_id,menu_id,name,qty,price,note,prep_minutes) VALUES(?,NULL,?,?,?,?,15)",oid,r.get("name"),qty,price,r.get("note"));}
 db.exec("UPDATE orders SET parent_order_id=?,source='WAITER' WHERE id=?",r.get("parent_order_id"),oid);
 db.exec("UPDATE waiter_extras SET price=?,status='Placed',order_id=?,updated=? WHERE id=?",price,oid,now(),id);return response(extra(id));}
}
