package com.yuru.archive.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
 
import java.lang.reflect.Method;
import java.security.Principal;
 
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
 
import com.yuru.archive.ai.injection.InjectionCheckService;
import com.yuru.archive.question.QuestionService;
 
/*
  管理画面コントローラーの単体テスト。
  StateChangeHttpContractTest と同じく、Spring コンテキストを起動しない standalone 構成で確認する。
 */
class AdminInjectionCheckControllerTest {
 
    private InjectionCheckService service;
    private QuestionService questionService;
    private MockMvc mockMvc;
 
    @BeforeEach
    void setUp() {
        service = mock(InjectionCheckService.class);
        when(service.getSuspiciousList(anyInt())).thenReturn(Page.empty());
        questionService = mock(QuestionService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminInjectionCheckController(service, questionService)).build();
    }
 
    @Test
    void controllerRequiresAdminRole() {
        PreAuthorize annotation = AdminInjectionCheckController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('ADMIN')");
    }
 
    @Test
    void markCleanIsPostOnly() throws Exception {
        Method method = AdminInjectionCheckController.class.getMethod(
                "markClean", Long.class, int.class, Principal.class, RedirectAttributes.class);
        assertThat(method.getAnnotation(PostMapping.class)).isNotNull();
        assertThat(method.getAnnotation(GetMapping.class)).isNull();
 
        mockMvc.perform(get("/admin/injection-checks/5/clean"))
                .andExpect(status().isMethodNotAllowed());
    }
 
    @Test
    void listShowsAdminView() throws Exception {
        AdminInjectionCheckController.class.getMethod("list", Model.class, int.class);
 
        mockMvc.perform(get("/admin/injection-checks").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/injection_checks"));
        verify(service).getSuspiciousList(2);
    }
 
    @Test
    void markCleanCallsServiceAndRedirects() throws Exception {
        when(service.markClean(5L, "admin-user")).thenReturn(true);
        Principal principal = () -> "admin-user";
 
        mockMvc.perform(post("/admin/injection-checks/5/clean").param("page", "1").principal(principal))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/injection-checks?page=1"))
                .andExpect(flash().attributeExists("message"));
        verify(service).markClean(5L, "admin-user");
    }

    // 2026-11 追加: 管理者による削除
    @Test
    void deleteIsPostOnly() throws Exception {
        Method method = AdminInjectionCheckController.class.getMethod(
                "deleteQuestion", Long.class, int.class, Principal.class, RedirectAttributes.class);
        assertThat(method.getAnnotation(PostMapping.class)).isNotNull();
        assertThat(method.getAnnotation(GetMapping.class)).isNull();

        mockMvc.perform(get("/admin/injection-checks/5/delete"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void deleteRemovesSuspiciousQuestion() throws Exception {
        when(service.isSuspicious(5L)).thenReturn(true);
        Principal principal = () -> "admin-user";

        mockMvc.perform(post("/admin/injection-checks/5/delete").param("page", "1").principal(principal))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/injection-checks?page=1"))
                .andExpect(flash().attributeExists("message"));
        verify(questionService).deleteQuestionWithFiles(5L);
    }

    @Test
    void deleteRefusesQuestionThatIsNotSuspicious() throws Exception {
        when(service.isSuspicious(5L)).thenReturn(false);
        Principal principal = () -> "admin-user";

        mockMvc.perform(post("/admin/injection-checks/5/delete").principal(principal))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("message"));
        verify(questionService, never()).deleteQuestionWithFiles(5L);
    }
}
