package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.service.QrService;
@RestController @RequestMapping("/api/v1/qr")
public class QrController {private final QrService service; public QrController(QrService service){this.service=service;} @PostMapping public QrResponse create(@RequestBody QrCreateRequest r){return service.create(r);} @GetMapping("/{reference}") public QrResponse get(@PathVariable String reference){return service.get(reference);}}
