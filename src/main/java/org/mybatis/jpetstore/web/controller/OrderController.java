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

import jakarta.servlet.http.HttpSession;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttributes;

@Controller
@RequestMapping("/order")
@SessionAttributes("order")
public class OrderController {

  private static final List<String> CARD_TYPE_LIST = Collections
      .unmodifiableList(Arrays.asList("Visa", "MasterCard", "American Express"));

  @Autowired
  private OrderService orderService;

  @ModelAttribute("order")
  public Order order() {
    return new Order();
  }

  @GetMapping("/list")
  public String listOrders(HttpSession session, Model model) {
    AccountSession accountBean = (AccountSession) session.getAttribute("accountBean");
    if (accountBean == null || !accountBean.isAuthenticated()) {
      model.addAttribute("messages", List.of("You must sign on before viewing orders."));
      return "account/SignonForm";
    }
    model.addAttribute("orderList", orderService.getOrdersByUsername(accountBean.getAccount().getUsername()));
    return "order/ListOrders";
  }

  @GetMapping("/new")
  public String newOrderForm(HttpSession session, Model model) {
    AccountSession accountBean = (AccountSession) session.getAttribute("accountBean");
    Cart cart = (Cart) session.getAttribute("cart");
    if (accountBean == null || !accountBean.isAuthenticated()) {
      model.addAttribute("messages",
          List.of("You must sign on before attempting to check out.  Please sign on and try checking out again."));
      return "account/SignonForm";
    }
    if (cart == null) {
      model.addAttribute("messages", List.of("An order could not be created because a cart could not be found."));
      return "common/Error";
    }
    Order order = new Order();
    order.initOrder(accountBean.getAccount(), cart);
    model.addAttribute("order", order);
    model.addAttribute("creditCardTypes", CARD_TYPE_LIST);
    return "order/NewOrderForm";
  }

  @PostMapping(params = "newOrder")
  public String newOrder(@ModelAttribute("order") Order order,
      @RequestParam(value = "shippingAddressRequired", required = false, defaultValue = "false") boolean shippingAddressRequired,
      @RequestParam(value = "confirmed", required = false, defaultValue = "false") boolean confirmed,
      HttpSession session, Model model) {
    if (shippingAddressRequired) {
      model.addAttribute("creditCardTypes", CARD_TYPE_LIST);
      return "order/ShippingForm";
    } else if (!confirmed) {
      model.addAttribute("order", order);
      return "order/ConfirmOrder";
    } else if (order != null) {
      orderService.insertOrder(order);
      Cart cart = (Cart) session.getAttribute("cart");
      if (cart != null) {
        session.removeAttribute("cart");
      }
      model.addAttribute("messages", List.of("Thank you, your order has been submitted."));
      model.addAttribute("order", order);
      return "order/ViewOrder";
    } else {
      model.addAttribute("messages", List.of("An error occurred processing your order (order was null)."));
      return "common/Error";
    }
  }

  @GetMapping("/{orderId}")
  public String viewOrder(@PathVariable int orderId, HttpSession session, Model model) {
    AccountSession accountBean = (AccountSession) session.getAttribute("accountBean");
    if (accountBean == null) {
      model.addAttribute("messages", List.of("Please sign on."));
      return "account/SignonForm";
    }
    Order order = orderService.getOrder(orderId);
    if (order != null && accountBean.getAccount().getUsername().equals(order.getUsername())) {
      model.addAttribute("order", order);
      return "order/ViewOrder";
    } else {
      model.addAttribute("messages", List.of("You may only view your own orders."));
      return "common/Error";
    }
  }

}
