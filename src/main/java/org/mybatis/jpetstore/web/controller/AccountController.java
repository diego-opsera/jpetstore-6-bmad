/*
 *    Copyright 2010-2026 the original author or authors.
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */
package org.mybatis.jpetstore.web.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.AccountService;
import org.mybatis.jpetstore.service.CatalogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/account")
public class AccountController {

  private static final List<String> LANGUAGE_LIST = Collections.unmodifiableList(Arrays.asList("english", "japanese"));
  private static final List<String> CATEGORY_LIST = Collections
      .unmodifiableList(Arrays.asList("FISH", "DOGS", "REPTILES", "CATS", "BIRDS"));

  @Autowired
  private AccountService accountService;
  @Autowired
  private CatalogService catalogService;

  /** Default landing for /account (Stripes @DefaultHandler equivalent). */
  @GetMapping({ "", "/" })
  public String signonForm(Model model) {
    addLists(model);
    return "account/SignonForm";
  }

  @GetMapping("/signon")
  public String signonFormExplicit(Model model) {
    addLists(model);
    return "account/SignonForm";
  }

  @PostMapping(params = "signon")
  public String signon(@RequestParam(required = false) String username, @RequestParam(required = false) String password,
      HttpSession session, Model model) {
    if (username == null || username.isBlank() || password == null || password.isBlank()) {
      model.addAttribute("messages", List.of("Username and password are required."));
      addLists(model);
      return "account/SignonForm";
    }
    Account account = accountService.getAccount(username, password);
    if (account == null) {
      model.addAttribute("messages", List.of("Invalid username or password.  Signon failed."));
      addLists(model);
      return "account/SignonForm";
    }
    account.setPassword(null);
    AccountSession accountBean = new AccountSession();
    accountBean.setAccount(account);
    accountBean.setMyList(catalogService.getProductListByCategory(account.getFavouriteCategoryId()));
    accountBean.setAuthenticated(true);
    session.setAttribute("accountBean", accountBean);
    return "redirect:/catalog";
  }

  @GetMapping("/signoff")
  public String signoff(HttpServletRequest request) {
    request.getSession().invalidate();
    return "redirect:/catalog";
  }

  @GetMapping("/new")
  public String newAccountForm(Model model) {
    addLists(model);
    return "account/NewAccountForm";
  }

  @PostMapping(params = "newAccount")
  public String newAccount(@RequestParam(required = false) String username,
      @RequestParam(required = false) String password, Account account, HttpSession session, Model model) {
    if (username == null || username.isBlank() || password == null || password.isBlank()) {
      model.addAttribute("messages", List.of("Username and password are required."));
      addLists(model);
      return "account/NewAccountForm";
    }
    account.setUsername(username);
    account.setPassword(password);
    accountService.insertAccount(account);
    Account stored = accountService.getAccount(username);
    AccountSession accountBean = new AccountSession();
    accountBean.setAccount(stored);
    accountBean.setMyList(catalogService.getProductListByCategory(stored.getFavouriteCategoryId()));
    accountBean.setAuthenticated(true);
    session.setAttribute("accountBean", accountBean);
    return "redirect:/catalog";
  }

  @GetMapping("/edit")
  public String editAccountForm(HttpSession session, Model model) {
    AccountSession accountBean = (AccountSession) session.getAttribute("accountBean");
    if (accountBean != null) {
      model.addAttribute("account", accountBean.getAccount());
    }
    addLists(model);
    return "account/EditAccountForm";
  }

  @PostMapping(params = "editAccount")
  public String editAccount(Account account, HttpSession session, Model model) {
    AccountSession accountBean = (AccountSession) session.getAttribute("accountBean");
    if (accountBean == null) {
      return "redirect:/account";
    }
    account.setUsername(accountBean.getAccount().getUsername());
    accountService.updateAccount(account);
    Account updated = accountService.getAccount(account.getUsername());
    accountBean.setAccount(updated);
    accountBean.setMyList(catalogService.getProductListByCategory(updated.getFavouriteCategoryId()));
    model.addAttribute("account", updated);
    addLists(model);
    return "account/EditAccountForm";
  }

  private void addLists(Model model) {
    model.addAttribute("languages", LANGUAGE_LIST);
    model.addAttribute("categories", CATEGORY_LIST);
  }

}
