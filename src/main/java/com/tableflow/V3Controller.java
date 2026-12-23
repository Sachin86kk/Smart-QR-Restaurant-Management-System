package com.tableflow;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
@RestController @RequestMapping("/api/v3")
public class V3Controller {
 private final V3Service s;
 V3Controller(V3Service s){this.s=s;}
 @GetMapping("/dashboard") Object dashboard(@RequestHeader(value="Authorization",defaultValue="") String a){return s.dashboard(a);}
 @PostMapping("/tables/{id}/activate") Object activate(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id){return s.activate(a,id);}
 @PostMapping("/guest/{qr}") Object join(@PathVariable String qr,@RequestBody JsonNode d){return s.join(qr,d);}
 @PostMapping("/tables/{id}/layout") Object layout(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return s.layout(a,id,d);}
 @PostMapping("/branches") Object branch(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return s.branch(a,d);}
 @PostMapping("/menu/{id}/settings") Object menu(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return s.menuSettings(a,id,d);}
 @PostMapping("/items/{id}/status") Object item(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return s.itemStatus(a,id,d);}
 @PostMapping("/suppliers") Object supplier(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return s.supplier(a,d);}
 @PostMapping("/purchases") Object purchase(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return s.purchase(a,d);}
 @PostMapping("/staff") Object staff(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return s.staffAccount(a,d);}
 @PostMapping("/staff/{id}/disable") Object disable(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id){return s.staffDisable(a,id);}
 @PostMapping("/settings") Object settings(@RequestHeader(value="Authorization",defaultValue="") String a,@RequestBody JsonNode d){return s.settings(a,d);}
 @GetMapping("/tables/{id}/invoice-preview") Object preview(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id){return s.invoicePreview(a,id);}
 @PostMapping("/tables/{id}/invoice") Object invoice(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody(required=false) JsonNode d){return s.invoiceWithDiscount(a,id,d);}
 @PostMapping("/tables/{id}/pos-release") Object posRelease(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody(required=false) JsonNode d){return d==null?s.posRelease(a,id):s.posReleaseOverride(a,id,d);}
 @GetMapping("/invoices/{id}") Object bill(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id){return s.bill(a,id);}
 @PostMapping("/invoices/{id}/payments") Object pay(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestBody JsonNode d){return s.pay(a,id,d);}
 @GetMapping("/bill") Object guestBill(@RequestHeader(value="X-Guest",defaultValue="") String g){return s.guestBill(g);}
 @PostMapping("/loyalty") Object loyalty(@RequestHeader(value="X-Guest",defaultValue="") String g,@RequestBody JsonNode d){return s.loyalty(g,d);}
 @PostMapping("/menu/{id}/photo") Object upload(@RequestHeader(value="Authorization",defaultValue="") String a,@PathVariable long id,@RequestParam("file") MultipartFile f)throws Exception{return s.photo(a,id,f.getContentType(),f.getBytes());}
 @GetMapping("/menu/{id}/photo") ResponseEntity<byte[]> photo(@PathVariable long id){var m=s.photo(id);return ResponseEntity.ok().header("X-Content-Type-Options","nosniff").cacheControl(CacheControl.noStore()).contentType(MediaType.parseMediaType((String)m.get("mime"))).body((byte[])m.get("content"));}
}
