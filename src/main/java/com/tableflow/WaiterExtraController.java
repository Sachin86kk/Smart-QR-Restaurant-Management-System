package com.tableflow;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v3")
public class WaiterExtraController {
 private final WaiterExtraService service;
 WaiterExtraController(WaiterExtraService service){this.service=service;}
 @PostMapping("/orders/{id}/extras") Object add(@RequestHeader(value="Authorization",defaultValue="") String auth,@PathVariable long id,@RequestBody JsonNode d){return service.add(auth,id,d);}
 @PostMapping("/extras/{id}/price") Object price(@RequestHeader(value="Authorization",defaultValue="") String auth,@PathVariable long id,@RequestBody JsonNode d){return service.confirm(auth,id,d);}
 @PostMapping("/extras/{id}/cancel") Object cancel(@RequestHeader(value="Authorization",defaultValue="") String auth,@PathVariable long id){return service.cancel(auth,id);}
}
