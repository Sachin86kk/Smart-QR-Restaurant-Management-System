package com.tableflow;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
@Controller
class PageController {
 @GetMapping({"/admin","/kitchen","/waiter","/t/{qr}"}) String page(){return "forward:/index.html";}
}
