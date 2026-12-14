package com.qingshi.item.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ItemMapperXmlTest {

    @Test
    void searchSqlOnlyQueriesOnSaleItemsAndSupportsCampusPriorityAndPriceSort() throws Exception {
        Configuration configuration = new Configuration();
        String resource = "mapper/item/ItemMapper.xml";
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            XMLMapperBuilder builder = new XMLMapperBuilder(
                    input,
                    configuration,
                    resource,
                    configuration.getSqlFragments()
            );
            builder.parse();
        }

        MappedStatement statement = configuration.getMappedStatement(
                "com.qingshi.item.mapper.ItemMapper.searchOnSale"
        );

        Map<String, Object> parameters = new HashMap<>();
        parameters.put("keyword", "book!%");
        parameters.put("categoryId", 2L);
        parameters.put("campusId", 3L);
        parameters.put("minPrice", new BigDecimal("10.00"));
        parameters.put("maxPrice", new BigDecimal("50.00"));
        parameters.put("condition", "九成新");
        parameters.put("currentCampusId", 10L);
        parameters.put("sort", "PRICE_ASC");

        BoundSql boundSql = statement.getBoundSql(parameters);
        String sql = boundSql.getSql().replaceAll("\\s+", " ");

        assertThat(sql).contains("WHERE status = 'ON_SALE'");
        assertThat(sql).contains("title LIKE CONCAT('%', ?, '%') ESCAPE '!'");
        assertThat(sql).contains("description LIKE CONCAT('%', ?, '%') ESCAPE '!'");
        assertThat(sql).contains("category_id = ?");
        assertThat(sql).contains("campus_id = ?");
        assertThat(sql).contains("price >= ?");
        assertThat(sql).contains("price <= ?");
        assertThat(sql).contains("item_condition = ?");
        assertThat(sql).contains("(campus_id = ?) DESC, price ASC, created_at DESC, id DESC");
    }
}
