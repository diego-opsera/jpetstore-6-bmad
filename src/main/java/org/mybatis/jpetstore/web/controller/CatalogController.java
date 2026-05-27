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

import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.service.CatalogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/catalog")
public class CatalogController {

  @Autowired
  private CatalogService catalogService;

  @GetMapping({ "", "/" })
  public String viewMain() {
    return "catalog/Main";
  }

  @GetMapping("/category/{categoryId}")
  public String viewCategory(@PathVariable String categoryId, Model model) {
    model.addAttribute("category", catalogService.getCategory(categoryId));
    model.addAttribute("productList", catalogService.getProductListByCategory(categoryId));
    return "catalog/Category";
  }

  @GetMapping("/product/{productId}")
  public String viewProduct(@PathVariable String productId, Model model) {
    model.addAttribute("product", catalogService.getProduct(productId));
    model.addAttribute("itemList", catalogService.getItemListByProduct(productId));
    return "catalog/Product";
  }

  @GetMapping("/item/{itemId}")
  public String viewItem(@PathVariable String itemId, Model model) {
    Item item = catalogService.getItem(itemId);
    model.addAttribute("item", item);
    model.addAttribute("product", item.getProduct());
    return "catalog/Item";
  }

  @PostMapping(params = "searchProducts")
  public String searchProducts(@RequestParam(required = false) String keyword, Model model) {
    if (keyword == null || keyword.isBlank()) {
      model.addAttribute("messages",
          java.util.List.of("Please enter a keyword to search for, then press the search button."));
      return "common/Error";
    }
    model.addAttribute("keyword", keyword);
    model.addAttribute("productList", catalogService.searchProductList(keyword.toLowerCase()));
    return "catalog/SearchProducts";
  }

}
