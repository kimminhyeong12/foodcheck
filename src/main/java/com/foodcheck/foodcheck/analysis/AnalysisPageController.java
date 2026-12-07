package com.foodcheck.foodcheck.analysis;

import java.security.Principal;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AnalysisPageController {
    private final AnalysisService analysisService;
    private final ScoreDisplay scoreDisplay;

    public AnalysisPageController(AnalysisService analysisService, ScoreDisplay scoreDisplay) {
        this.analysisService = analysisService;
        this.scoreDisplay = scoreDisplay;
    }

    @GetMapping("/analyses/{id}")
    public String result(Principal principal, @PathVariable long id, Model model) {
        model.addAttribute("analysis", analysisService.get(principal.getName(), id));
        model.addAttribute("menu", "history");
        return "result";
    }

    @GetMapping("/analyses/{id}/photo")
    public ResponseEntity<byte[]> photo(Principal principal, @PathVariable long id) {
        return image(analysisService.getImage(principal.getName(), id).getPhoto(), MediaType.IMAGE_JPEG);
    }

    @GetMapping("/analyses/{id}/heatmap")
    public ResponseEntity<byte[]> heatmap(Principal principal, @PathVariable long id) {
        return image(analysisService.getImage(principal.getName(), id).getHeatmap(), MediaType.IMAGE_PNG);
    }

    @GetMapping("/analyses/{id}/thumbnail")
    public ResponseEntity<byte[]> thumbnail(Principal principal, @PathVariable long id) {
        return image(analysisService.getImage(principal.getName(), id).getThumbnail(), MediaType.IMAGE_JPEG);
    }

    @PostMapping("/analyses/{id}/delete")
    public String delete(Principal principal, @PathVariable long id, RedirectAttributes redirect) {
        analysisService.delete(principal.getName(), id);
        redirect.addFlashAttribute("message", "분석기록을 삭제했습니다.");
        return "redirect:/history";
    }

    @GetMapping("/history")
    public String history(Principal principal,
                          @RequestParam(defaultValue = "all") String filter,
                          @RequestParam(defaultValue = "latest") String sort,
                          @RequestParam(defaultValue = "0") int page,
                          Model model) {
        // 점수를 끄면 점수로 거르거나 정렬하지 않는다
        boolean showScore = scoreDisplay.enabled();
        var historyFilter = showScore ? HistoryFilter.from(filter) : HistoryFilter.ALL;
        boolean sortByScore = showScore && "score".equals(sort);
        model.addAttribute("menu", "history");
        model.addAttribute("filters", HistoryFilter.values());
        model.addAttribute("filter", historyFilter);
        model.addAttribute("sort", sortByScore ? "score" : "latest");
        model.addAttribute("page", analysisService.history(principal.getName(), historyFilter, sortByScore, page));
        model.addAttribute("summary", analysisService.summary(principal.getName()));
        return "history";
    }

    // 본인만 볼 수 있는 사진이라 공유 캐시에는 저장하지 않는다
    private static ResponseEntity<byte[]> image(byte[] bytes, MediaType type) {
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .body(bytes);
    }
}
