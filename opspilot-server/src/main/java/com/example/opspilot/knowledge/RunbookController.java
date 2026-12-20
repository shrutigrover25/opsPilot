package com.example.opspilot.knowledge;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/runbooks")
public class RunbookController {

    private final RunbookService service;

    public RunbookController(RunbookService service) {
        this.service = service;
    }

    @PostMapping
    public RunbookDocument upload(@RequestBody RunbookRequest request) {
        return service.upload(request);
    }

    @PostMapping(value = "/pdf", consumes = "multipart/form-data")
    public RunbookDocument uploadPdf(@RequestPart("file") MultipartFile file,
                                     @RequestParam String title,
                                     @RequestParam(required = false) String service,
                                     @RequestParam(required = false) String source) {
        return this.service.uploadPdf(file, title, service, source);
    }

    @GetMapping
    public List<RunbookDocument> list() {
        return service.list();
    }

    @GetMapping("/search")
    public List<RunbookSearchResult> search(@RequestParam String query,
                                            @RequestParam(defaultValue = "4") int limit) {
        return service.search(query, limit);
    }

    public record RunbookRequest(String title, String service, String content, String source) {}
}
