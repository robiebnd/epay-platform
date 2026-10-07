package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.api.ProviderCreateRequest; import zw.epay.core.domain.Provider; import zw.epay.core.service.ProviderService;
@RestController @RequestMapping("/api/v1/integrations/providers")
public class ProviderController {private final ProviderService service; public ProviderController(ProviderService service){this.service=service;} @PostMapping public Provider register(@RequestBody ProviderCreateRequest r){return service.register(r);} @GetMapping("/{code}") public Provider get(@PathVariable String code){return service.get(code);}}
