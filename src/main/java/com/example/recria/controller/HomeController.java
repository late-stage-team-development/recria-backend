package com.example.recria.controller;

import com.example.recria.dev.DevelopmentUserContext;
import com.example.recria.service.HomeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

/** ホーム画面を扱うController。 */
@Controller
public class HomeController {
    private static final Logger log = LoggerFactory.getLogger(HomeController.class);

    private final HomeService homeService;
    private final DevelopmentUserContext userContext;

    public HomeController(HomeService homeService, DevelopmentUserContext userContext) {
        this.homeService = homeService;
        this.userContext = userContext;
    }

    /** API-03 ホーム */
    @GetMapping("/home")
    public String home(Model model) {
        model.addAttribute("home", homeService.getHome(currentUserId()));
        return "home";
    }

    /**
     * ログイン中のユーザーIDを取得する。
     * 認証が入るまではチーム共通の DevelopmentUserContext（app.dev.user-id、既定は1）を使う。
     */
    private Long currentUserId() {
        return userContext.getUserId();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ModelAndView handleStatus(ResponseStatusException e) {
        if (e.getStatusCode() == HttpStatus.UNAUTHORIZED) {
            return new ModelAndView("redirect:/login");
        }
        return handleUnexpected(e);
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleUnexpected(Exception e) {
        log.error("想定外のエラーが発生しました", e);
        return new ModelAndView("error/500", HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
