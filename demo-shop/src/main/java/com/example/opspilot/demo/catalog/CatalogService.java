package com.example.opspilot.demo.catalog;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.LongStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CatalogService {

    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);

    private final List<Product> products = LongStream.rangeClosed(1, 23)
            .mapToObj(i -> new Product(i, "Product " + i, BigDecimal.valueOf(199 + i * 50)))
            .toList();

    /** Pages are 1-based, like the website shows them. */
    public List<Product> page(int page, int size) {
        log.info("Listing products page={} size={}", page, size);
        int from = (page - 1) * size;
        int to = from + size;
        return products.subList(from, to);
    }
}
