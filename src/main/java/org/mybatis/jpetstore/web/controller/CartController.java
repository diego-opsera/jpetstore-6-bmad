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

import java.util.Iterator;

import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.CartItem;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.service.CatalogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttributes;

@Controller
@RequestMapping("/cart")
@SessionAttributes("cart")
public class CartController {

  @Autowired
  private CatalogService catalogService;

  @ModelAttribute("cart")
  public Cart cart() {
    return new Cart();
  }

  @GetMapping({ "", "/" })
  public String viewCart(@ModelAttribute("cart") Cart cart, Model model) {
    model.addAttribute("cart", cart);
    return "cart/Cart";
  }

  @PostMapping(params = "addItemToCart")
  public String addItemToCartPost(@RequestParam(required = false) String workingItemId,
      @ModelAttribute("cart") Cart cart, Model model) {
    return addToCart(workingItemId, cart, model);
  }

  @GetMapping("/add")
  public String addItemToCartGet(@RequestParam(required = false) String workingItemId,
      @ModelAttribute("cart") Cart cart, Model model) {
    return addToCart(workingItemId, cart, model);
  }

  private String addToCart(String workingItemId, Cart cart, Model model) {
    if (workingItemId == null || workingItemId.isBlank()) {
      model.addAttribute("messages", java.util.List.of("Invalid item ID: cannot add item to cart."));
      return "common/Error";
    }
    if (cart.containsItemId(workingItemId)) {
      cart.incrementQuantityByItemId(workingItemId);
    } else {
      boolean isInStock = catalogService.isItemInStock(workingItemId);
      Item item = catalogService.getItem(workingItemId);
      cart.addItem(item, isInStock);
    }
    return "cart/Cart";
  }

  @PostMapping(params = "removeItemFromCart")
  public String removeItemFromCart(@RequestParam(required = false) String workingItemId,
      @ModelAttribute("cart") Cart cart, Model model) {
    if (workingItemId == null || workingItemId.isBlank()) {
      model.addAttribute("messages", java.util.List.of("Invalid item ID: cannot remove item from cart."));
      return "common/Error";
    }
    Item removed = cart.removeItemById(workingItemId);
    if (removed == null) {
      model.addAttribute("messages", java.util.List.of("Attempted to remove null CartItem from Cart."));
      return "common/Error";
    }
    return "cart/Cart";
  }

  @PostMapping(params = "updateCartQuantities")
  public String updateCartQuantities(@ModelAttribute("cart") Cart cart, HttpServletRequest request) {
    Iterator<CartItem> cartItems = cart.getAllCartItems();
    while (cartItems.hasNext()) {
      CartItem cartItem = cartItems.next();
      String itemId = cartItem.getItem().getItemId();
      try {
        int quantity = Integer.parseInt(request.getParameter(itemId));
        cart.setQuantityByItemId(itemId, quantity);
        if (quantity < 1) {
          cartItems.remove();
        }
      } catch (NumberFormatException e) {
        // ignore invalid numeric input on purpose
      }
    }
    return "cart/Cart";
  }

  @PostMapping("/checkout")
  public String checkOut(@ModelAttribute("cart") Cart cart, Model model) {
    model.addAttribute("cart", cart);
    return "cart/Checkout";
  }

  @GetMapping("/checkout")
  public String checkOutGet(@ModelAttribute("cart") Cart cart, Model model) {
    return checkOut(cart, model);
  }

}
