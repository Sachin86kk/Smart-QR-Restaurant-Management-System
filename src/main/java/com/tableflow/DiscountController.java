package com.tableflow;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v3")
public class DiscountController {
 private final DiscountService discounts;
 DiscountController(DiscountService discounts){this.discounts=discounts;}
 @PostMapping("/discounts") Object add(@RequestHeader(value="Authorization",defaultValue="") String auth,@RequestBody JsonNode d){return discounts.save(auth,0,d);}
 @PostMapping("/discounts/{id}") Object edit(@RequestHeader(value="Authorization",defaultValue="") String auth,@PathVariable long id,@RequestBody JsonNode d){return discounts.save(auth,id,d);}
 @PostMapping("/discounts/select") Object select(@RequestHeader(value="X-Guest",defaultValue="") String guest,@RequestBody JsonNode d){return discounts.selectGuest(guest,d);}
 @PostMapping("/tables/{id}/discount") Object staffSelect(@RequestHeader(value="Authorization",defaultValue="") String auth,@PathVariable long id,@RequestBody JsonNode d){return discounts.selectStaff(auth,id,d);}
}
