package com.pay_my_buddy.OC_P6.web;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.pay_my_buddy.OC_P6.dto.AcknowledgementResponse;
import com.pay_my_buddy.OC_P6.dto.LoanDetailResponse;
import com.pay_my_buddy.OC_P6.dto.LoanProposalRequest;
import com.pay_my_buddy.OC_P6.dto.LoansOverviewResponse;
import com.pay_my_buddy.OC_P6.dto.PostponeAnswerRequest;
import com.pay_my_buddy.OC_P6.dto.PostponeRequest;
import com.pay_my_buddy.OC_P6.dto.ScheduleLineResponse;
import com.pay_my_buddy.OC_P6.dto.SchedulePreviewRequest;
import com.pay_my_buddy.OC_P6.security.AuthenticatedUser;
import com.pay_my_buddy.OC_P6.service.LoanService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** Prêts entre amis. */
@RestController
@RequestMapping("/api/loans")
@RequiredArgsConstructor
public class LoanController {

    private static final MediaType CALENDAR = MediaType.parseMediaType("text/calendar;charset=UTF-8");

    private final LoanService loanService;

    @GetMapping
    public LoansOverviewResponse overview(@AuthenticationPrincipal AuthenticatedUser user) {
        return loanService.overview(user.getId());
    }

    /** Aperçu de l'échéancier pendant la saisie (aucune donnée enregistrée). */
    @PostMapping("/preview")
    public List<ScheduleLineResponse> preview(@Valid @RequestBody SchedulePreviewRequest request) {
        return loanService.preview(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LoanDetailResponse propose(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody LoanProposalRequest request) {
        return loanService.propose(user.getId(), request);
    }

    @GetMapping("/{id}")
    public LoanDetailResponse detail(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return loanService.detail(id, user.getId());
    }

    @PostMapping("/{id}/accept")
    public LoanDetailResponse accept(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return loanService.accept(id, user.getId());
    }

    @PostMapping("/{id}/decline")
    public LoanDetailResponse decline(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return loanService.decline(id, user.getId());
    }

    @PostMapping("/{id}/cancel")
    public LoanDetailResponse cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return loanService.cancel(id, user.getId());
    }

    @PostMapping("/{id}/repay")
    public LoanDetailResponse repay(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return loanService.repayNext(id, user.getId());
    }

    @PostMapping("/{id}/installments/{number}/postpone")
    public LoanDetailResponse requestPostponement(@AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id, @PathVariable int number, @Valid @RequestBody PostponeRequest request) {
        return loanService.requestPostponement(id, number, user.getId(), request.newDate());
    }

    @PostMapping("/{id}/installments/{number}/postpone/answer")
    public LoanDetailResponse answerPostponement(@AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id, @PathVariable int number, @Valid @RequestBody PostponeAnswerRequest request) {
        return loanService.answerPostponement(id, number, user.getId(), request.accepted());
    }

    @GetMapping("/{id}/acknowledgement")
    public AcknowledgementResponse acknowledgement(@AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id) {
        return loanService.acknowledgement(id, user.getId());
    }

    @GetMapping("/{id}/calendar.ics")
    public ResponseEntity<String> calendar(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        return ResponseEntity.ok()
                .contentType(CALENDAR)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"pret-" + id + ".ics\"")
                .body(loanService.calendar(id, user.getId()));
    }
}
