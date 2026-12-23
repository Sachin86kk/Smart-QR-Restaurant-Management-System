package com.tableflow;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
@Controller
class PageController {
 @GetMapping("/admin") String admin(){return "forward:/workspace-admin.html";}
 @GetMapping("/kitchen") String kitchen(){return "forward:/workspace-kitchen.html";}
 @GetMapping("/waiter") String waiter(){return "forward:/workspace-waiter.html";}
 @GetMapping("/t/{qr}") String customer(){return "forward:/index.html";}
}
