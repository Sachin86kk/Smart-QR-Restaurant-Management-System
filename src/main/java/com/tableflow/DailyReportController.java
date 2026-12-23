package com.tableflow;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v3/reports")
public class DailyReportController {
 private final DailyReportService reports;
 DailyReportController(DailyReportService reports){this.reports=reports;}
 @GetMapping("/daily") Object report(@RequestHeader(value="Authorization",defaultValue="") String auth,@RequestParam(defaultValue="") String date){return reports.report(auth,date);}
 @GetMapping(value="/daily/pdf",produces=MediaType.APPLICATION_PDF_VALUE) ResponseEntity<byte[]> pdf(@RequestHeader(value="Authorization",defaultValue="") String auth,@RequestParam(defaultValue="") String date)throws java.io.IOException{var r=reports.report(auth,date);byte[] bytes=DailyReportPdf.render(r);return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"TableFlow-Daily-"+r.get("date")+".pdf\"").contentType(MediaType.APPLICATION_PDF).body(bytes);}
}
