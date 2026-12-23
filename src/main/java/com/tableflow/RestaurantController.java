package com.tableflow;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import jakarta.servlet.http.HttpServletRequest;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
public class RestaurantController {
 private final RestaurantService svc;
 @Value("${tableflow.public-base}") String publicBase;
 RestaurantController(RestaurantService svc){this.svc=svc;}
 @GetMapping("/health") Map<String,Object> health(){return Map.of("ok",true,"version","java-v2");}
 @PostMapping("/api/login") Object login(@RequestBody JsonNode d){return svc.login(d);}
 @PostMapping("/api/logout") Object logout(@RequestHeader(value="Authorization",defaultValue="") String a){return svc.logout(a);}
 @PostMapping("/api/guest/{qr}") Object join(@PathVariable String qr,@RequestHeader(value="X-Guest",defaultValue="") String g){return svc.join(qr,g);}
 @GetMapping("/api/customer") Object customer(@RequestHeader(value="X-Guest",defaultValue="") String g){return svc.customer(g);}
 @GetMapping("/api/staff") Object staff(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestParam(value="date",defaultValue="") String date){return svc.staff(a,date);}
 @PostMapping("/api/orders") Object order(@RequestHeader(value="X-Guest",defaultValue="") String g,@RequestBody JsonNode d){return svc.order(g,d);}
 @PostMapping("/api/orders/{id}/status") Object status(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return svc.orderStatus(a,id,d);}
 @PostMapping("/api/v3/orders/{id}/cancel") Object customerCancel(@RequestHeader(value="X-Guest",defaultValue="") String g,@PathVariable long id,@RequestBody JsonNode d){return svc.customerCancel(g,id,d);}
 @PostMapping("/api/v3/tables/{id}/release") Object releaseSettled(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id){return svc.releaseSettled(a,id);}
 @PostMapping("/api/calls") Object call(@RequestHeader(value="X-Guest",defaultValue="") String g,@RequestBody JsonNode d){return svc.call(g,d);}
 @PostMapping("/api/calls/{id}/status") Object callStatus(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return svc.callStatus(a,id,d);}
 @PostMapping("/api/tables") Object table(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return svc.addTable(a,d);}
 @PostMapping("/api/tables/{id}") Object updateTable(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return svc.updateTable(a,id,d);}
 @PostMapping("/api/tables/{id}/release") Object release(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id){return svc.release(a,id);}
 @GetMapping(value="/api/qr/{id}",produces="image/png") ResponseEntity<byte[]> qr(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,HttpServletRequest r)throws Exception{String token=svc.qrToken(a,id);String base=publicBase.isBlank()?r.getRequestURL().toString().split("/api/qr/")[0]:publicBase.replaceAll("/+$","");var matrix=new QRCodeWriter().encode(base+"/t/"+token,BarcodeFormat.QR_CODE,320,320);var out=new ByteArrayOutputStream();MatrixToImageWriter.writeToStream(matrix,"PNG",out);return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_PNG).body(out.toByteArray());}
 @PostMapping("/api/ingredients") Object ingredient(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return svc.addIngredient(a,d);}
 @PostMapping("/api/ingredients/{id}") Object editIngredient(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return svc.editIngredient(a,id,d);}
 @PostMapping("/api/menu") Object menu(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return svc.editMenu(a,0,d);}
 @PostMapping("/api/menu/{id}") Object editMenu(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return svc.editMenu(a,id,d);}
}
