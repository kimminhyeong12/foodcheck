package com.foodcheck.foodcheck.analysis;

import com.foodcheck.foodcheck.member.Member;
import com.foodcheck.foodcheck.member.MemberRepository;
import com.foodcheck.foodcheck.member.MemberService;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AnalysisService {
    static final int PAGE_SIZE = 20;
    static final long MAX_PREVIEW_BYTES = 5L * 1024 * 1024;

    private final MemberService memberService;
    private final MemberRepository memberRepository;
    private final AnalysisRepository analysisRepository;
    private final AnalysisImageRepository imageRepository;
    private final PredictionClient predictionClient;
    private final ImageProcessor imageProcessor;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public AnalysisService(MemberService memberService, MemberRepository memberRepository,
                           AnalysisRepository analysisRepository, AnalysisImageRepository imageRepository,
                           PredictionClient predictionClient, ImageProcessor imageProcessor,
                           TransactionTemplate transaction, Clock clock) {
        this.memberService = memberService;
        this.memberRepository = memberRepository;
        this.analysisRepository = analysisRepository;
        this.imageRepository = imageRepository;
        this.predictionClient = predictionClient;
        this.imageProcessor = imageProcessor;
        this.transaction = transaction;
        this.clock = clock;
    }

    /**
     * 분석 횟수를 먼저 1회 차감하고, 분석이나 저장이 실패하면 되돌린다.
     * 분석 서버 호출은 수십 초가 걸릴 수 있어 DB 트랜잭션 밖에서 한다.
     *
     * @param preview 브라우저가 회전을 적용해 줄인 JPEG. 기록 저장에만 쓰고, 모델에는 원본을 보낸다.
     * @param box     사용자가 고른 영역. null이면 사진 전체를 분석한다
     */
    public AnalysisResult analyze(String username, MultipartFile image, MultipartFile preview, RegionBox box) {
        if (image == null || image.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "분석할 사진을 선택해주세요.");
        }
        if (preview != null && preview.getSize() > MAX_PREVIEW_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "미리보기 이미지가 너무 큽니다.");
        }

        Member member = memberService.get(username);
        Integer used = transaction.execute(status -> memberRepository.useCredit(member.getId()));
        if (used == null || used == 0) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "남은 분석 횟수가 없습니다.");
        }

        try {
            Prediction prediction = predictionClient.predict(image, box);
            byte[] photoSource = preview != null && !preview.isEmpty() ? preview.getBytes() : image.getBytes();
            var images = imageProcessor.prepare(photoSource, prediction.heatmapDataUrl());

            Analysis saved = transaction.execute(status -> {
                var analysis = analysisRepository.save(new Analysis(
                        memberRepository.getReferenceById(member.getId()),
                        cleanFilename(image.getOriginalFilename()),
                        prediction.forgedScore(),
                        LocalDateTime.now(clock)));
                if (box != null) {
                    analysis.recordRegion(prediction);
                }
                imageRepository.save(new AnalysisImage(
                        analysis, images.photo(), images.heatmap(), images.thumbnail()));
                return analysis;
            });

            int remaining = memberService.get(username).getCredits();
            String level = saved.hasScore() ? saved.getLevel().getLabel() : null;
            return new AnalysisResult(saved.getId(), saved.getScore(), level,
                    "/analyses/" + saved.getId(), remaining);
        } catch (RuntimeException | IOException e) {
            transaction.executeWithoutResult(status -> memberRepository.refundCredit(member.getId()));
            if (e instanceof IOException) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "사진을 읽을 수 없습니다.", e);
            }
            throw (RuntimeException) e;
        }
    }

    @Transactional(readOnly = true)
    public Analysis get(String username, long id) {
        return analysisRepository.findByIdAndMember(id, memberService.get(username))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "분석기록을 찾을 수 없습니다."));
    }

    @Transactional(readOnly = true)
    public AnalysisImage getImage(String username, long id) {
        var analysis = get(username, id);
        return imageRepository.findById(analysis.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "이미지를 찾을 수 없습니다."));
    }

    @Transactional
    public void delete(String username, long id) {
        var analysis = get(username, id);
        imageRepository.deleteById(analysis.getId());
        analysisRepository.delete(analysis);
    }

    @Transactional(readOnly = true)
    public Page<Analysis> history(String username, HistoryFilter filter, boolean sortByScore, int page) {
        var member = memberService.get(username);
        Sort sort = sortByScore
                ? Sort.by(Sort.Order.desc("score").nullsLast(), Sort.Order.desc("createdAt"))
                : Sort.by(Sort.Order.desc("createdAt"));
        var pageable = PageRequest.of(Math.max(page, 0), PAGE_SIZE, sort);
        int suspectFrom = ScoreLevel.MEDIUM.getMinScore();
        return switch (filter) {
            case ALL -> analysisRepository.findByMember(member, pageable);
            case SUSPECT -> analysisRepository.findByMemberAndScoreGreaterThanEqual(member, suspectFrom, pageable);
            case NORMAL -> analysisRepository.findByMemberAndScoreLessThan(member, suspectFrom, pageable);
        };
    }

    @Transactional(readOnly = true)
    public HistorySummary summary(String username) {
        var member = memberService.get(username);
        long total = analysisRepository.countByMember(member);
        long high = analysisRepository.countByMemberAndScoreGreaterThanEqual(member, ScoreLevel.HIGH.getMinScore());
        long mediumOrHigh = analysisRepository.countByMemberAndScoreGreaterThanEqual(
                member, ScoreLevel.MEDIUM.getMinScore());
        // 점수가 없는 기록은 어느 단계에도 넣지 않는다
        long low = analysisRepository.countByMemberAndScoreLessThan(member, ScoreLevel.MEDIUM.getMinScore());
        return new HistorySummary(total, high, mediumOrHigh - high, low);
    }

    /** 회원 탈퇴 시 그 회원의 기록과 이미지를 모두 지운다. */
    @Transactional
    public void deleteAllOf(Member member) {
        imageRepository.deleteAllByMember(member);
        analysisRepository.deleteAllByMember(member);
    }

    static String cleanFilename(String filename) {
        String name = StringUtils.getFilename(StringUtils.cleanPath(filename == null ? "" : filename));
        if (name == null || name.isBlank()) {
            return null;
        }
        return name.length() > 100 ? name.substring(0, 100) : name;
    }
}
