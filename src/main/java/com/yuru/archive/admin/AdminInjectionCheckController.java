package com.yuru.archive.admin;

import java.security.Principal;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
 
import com.yuru.archive.ai.injection.InjectionCheckService;
import com.yuru.archive.question.QuestionService;
import com.yuru.archive.util.LogSanitizer;
 
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
 
/*
  プロンプトインジェクション判定の管理画面（2026-11 追加・7段階）。
 
  - ROLE_ADMIN のみ利用できる（SecurityConfig の /admin/** と、このクラスの @PreAuthorize の二重チェック）。
  - SUSPICIOUS と判定された質問の一覧を表示し、誤判定を CLEAN に戻せる。
  - 2026-11 追加: 悪意のある投稿と確認した質問は削除できる（回答・添付ファイル・判定結果も一緒に削除）。
    管理者が削除できるのは SUSPICIOUS の質問だけ。削除は元に戻せないため、ログに記録する。
  - 状態を変更する操作は POST のみ（CSRF トークン必須）。
 */
@Slf4j
@Controller
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@RequestMapping("/admin/injection-checks")
public class AdminInjectionCheckController {
 
    private final InjectionCheckService injectionCheckService;
    private final QuestionService questionService;
 
    @GetMapping
    public String list(Model model, @RequestParam(value = "page", defaultValue = "0") int page) {
        model.addAttribute("paging", injectionCheckService.getSuspiciousList(page));
        model.addAttribute("checkEnabled", injectionCheckService.isEnabled());
        return "admin/injection_checks";
    }
 
    @PostMapping("/{questionId}/clean")
    public String markClean(
            @PathVariable("questionId") Long questionId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        boolean changed = injectionCheckService.markClean(questionId, principal.getName());
        redirectAttributes.addFlashAttribute("message",
                changed ? "質問 #" + questionId + " を「問題なし」に変更しました。"
                        : "質問 #" + questionId + " は変更できませんでした（すでに変更済み、または対象外です）。");
        return "redirect:/admin/injection-checks?page=" + Math.max(page, 0);
    }

    // 2026-11 追加: 「要確認」の質問を削除する（作成者本人による削除と同じ処理を使う）
    @PostMapping("/{questionId}/delete")
    public String deleteQuestion(
            @PathVariable("questionId") Long questionId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        if (!injectionCheckService.isSuspicious(questionId)) {
            redirectAttributes.addFlashAttribute("message",
                    "質問 #" + questionId + " は削除できませんでした（要確認の質問ではないか、すでに削除されています）。");
            return "redirect:/admin/injection-checks?page=" + Math.max(page, 0);
        }

        questionService.deleteQuestionWithFiles(questionId);
        log.info("管理者が質問を削除しました: questionId={}, admin={}",
                questionId, LogSanitizer.clean(principal.getName()));
        redirectAttributes.addFlashAttribute("message", "質問 #" + questionId + " を削除しました。");
        return "redirect:/admin/injection-checks?page=" + Math.max(page, 0);
    }
}
