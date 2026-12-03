package vn.rikkei.jobmatch.ai;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiMatchingService aiMatchingService;

    public AiController(AiMatchingService aiMatchingService) {
        this.aiMatchingService = aiMatchingService;
    }

    // AI-CHANGE: [J1] Endpoint POST /api/ai/match phân tích CV và gợi ý việc làm phù hợp qua LLM
    @PostMapping("/match")
    public AiMatchResponse match(@Valid @RequestBody AiMatchRequest req) {
        return aiMatchingService.match(req);
    }
}
