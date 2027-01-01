package me.roton.zerotick.lot.catalog;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import me.roton.zerotick.ApiIT;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CatalogApiIT extends ApiIT {
    private static final String BRATISLAVA = "Bratislava Port";
    private static final String KOSICE = "Košice East";
    private static final String BRNO = "Brno South";

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private String seller;
    private String make;

    @BeforeEach
    void newSellerAndMake() throws Exception {
        seller = sellerToken(uniqueEmail());
        make = "MK" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    @Test
    void guestSeesPublishedLot() throws Exception {
        long id = lot("Golf", 2019, "FRONT_END", BRNO, "500");

        mockMvc.perform(get("/api/lots?make=" + make))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(24))
            .andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.items.length()").value(1))
            .andExpect(jsonPath("$.items[0].id").value(id))
            .andExpect(jsonPath("$.items[0].make").value(make))
            .andExpect(jsonPath("$.items[0].model").value("Golf"))
            .andExpect(jsonPath("$.items[0].year").value(2019))
            .andExpect(jsonPath("$.items[0].primaryDamage").value("FRONT_END"))
            .andExpect(jsonPath("$.items[0].odometerKm").value(84000))
            .andExpect(jsonPath("$.items[0].yard.name").value(BRNO))
            .andExpect(jsonPath("$.items[0].status").value("LISTED"))
            .andExpect(jsonPath("$.items[0].price").value(500.0));
    }

    @Test
    void eachFilterWorks() throws Exception {
        long golf = lot("Golf", 2015, "HAIL", BRNO, "500");
        long passat = lot("Passat", 2020, "BURN", KOSICE, "900");
        setStatus(passat, "LIVE");

        assertThat(ids("")).containsExactlyInAnyOrder(golf, passat);
        assertThat(ids("model=gOLF")).containsExactly(golf);
        assertThat(ids("yearFrom=2020")).containsExactly(passat);
        assertThat(ids("yearFrom=2015")).containsExactlyInAnyOrder(golf, passat);
        assertThat(ids("yearTo=2015")).containsExactly(golf);
        assertThat(ids("damage=BURN")).containsExactly(passat);
        assertThat(ids("yardId=" + yardId(KOSICE))).containsExactly(passat);
        assertThat(ids("status=LIVE")).containsExactly(passat);
        assertThat(ids("priceFrom=900")).containsExactly(passat);
        assertThat(ids("priceTo=500")).containsExactly(golf);
        assertThat(ids("priceTo=899.99")).containsExactly(golf);
    }

    @Test
    void makeIgnoresCaseAndSpaces() throws Exception {
        long id = lot("Golf", 2015, "HAIL", BRNO, "500");

        String body = mockMvc.perform(get("/api/lots").param("make", " " + make.toLowerCase() + " "))
            .andReturn().getResponse().getContentAsString();

        assertThat(readIds(body)).containsExactly(id);
    }

    @Test
    void filtersWorkTogether() throws Exception {
        long match = lot("Golf", 2018, "HAIL", BRNO, "700");
        lot("Golf", 2010, "HAIL", BRNO, "700");
        lot("Golf", 2018, "BURN", BRNO, "700");
        lot("Golf", 2018, "HAIL", KOSICE, "700");
        lot("Golf", 2018, "HAIL", BRNO, "5000");
        lot("Polo", 2018, "HAIL", BRNO, "700");

        assertThat(ids("model=golf&yearFrom=2017&yearTo=2019&damage=HAIL&status=LISTED&priceFrom=600&priceTo=800&yardId=" + yardId(BRNO)))
            .containsExactly(match);
    }

    @Test
    void emptyParametersAreIgnored() throws Exception {
        long id = lot("Golf", 2018, "HAIL", BRNO, "700");

        assertThat(ids("model=&yearFrom=&yearTo=&damage=&yardId=&status=&priceFrom=&priceTo=&sort=&page=&size=")).containsExactly(id);
    }

    @Test
    void priceIsCurrentBidWhenThereIsOne() throws Exception {
        long id = lot("Golf", 2018, "HAIL", BRNO, "500");
        jdbc.update("update lots set current_bid = 1200 where id = ?", id);

        assertThat(ids("priceFrom=1200&priceTo=1200")).containsExactly(id);
        assertThat(ids("priceTo=500")).isEmpty();
        details(id)
            .andExpect(jsonPath("$.price").value(1200.0))
            .andExpect(jsonPath("$.startingBid").value(500.0))
            .andExpect(jsonPath("$.currentBid").value(1200.0));
    }

    @Test
    void draftsAndCanceledLotsAreHidden() throws Exception {
        for (String hidden : List.of("DRAFT", "CANCELED")) {
            long id = lot("Golf", 2018, "HAIL", BRNO, "500");
            setStatus(id, hidden);

            assertThat(ids("")).isEmpty();
            assertThat(ids("status=" + hidden)).isEmpty();
            details(id).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("LOT_NOT_FOUND"));
        }
        details(999_999_999).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("LOT_NOT_FOUND"));
    }

    @Test
    void makesAreUniqueAndSorted() throws Exception {
        String second = make;
        lot("Golf", 2018, "HAIL", BRNO, "500");
        lot("Passat", 2019, "BURN", BRNO, "500");
        String first = "AA" + make;
        make = first;
        lot("Polo", 2020, "SIDE", BRNO, "500");

        assertThat(makes()).containsSubsequence(first, second).doesNotHaveDuplicates();
    }

    @Test
    void makesWithoutActiveLotsAreHidden() throws Exception {
        long id = lot("Golf", 2018, "HAIL", BRNO, "500");

        for (String status : List.of("LISTED", "PRE_BIDDING", "LIVE")) {
            setStatus(id, status);
            assertThat(makes()).contains(make);
        }
        for (String status : List.of("DRAFT", "CANCELED", "SOLD", "NOT_SOLD")) {
            setStatus(id, status);
            assertThat(makes()).doesNotContain(make);
        }
    }

    @Test
    void finishedLotsAreShownOnlyOnRequest() throws Exception {
        long id = lot("Golf", 2018, "HAIL", BRNO, "500");
        setStatus(id, "SOLD");

        assertThat(ids("")).isEmpty();
        assertThat(ids("status=SOLD")).containsExactly(id);
        details(id).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SOLD"));
    }

    @Test
    void lotsAreSorted() throws Exception {
        long first = lot("Golf", 2018, "HAIL", BRNO, "900");
        long second = lot("Golf", 2020, "HAIL", BRNO, "500");
        long third = lot("Golf", 2015, "HAIL", BRNO, "700");

        assertThat(ids("")).containsExactly(third, second, first);
        assertThat(ids("sort=NEWEST")).containsExactly(third, second, first);
        assertThat(ids("sort=PRICE_ASC")).containsExactly(second, third, first);
        assertThat(ids("sort=PRICE_DESC")).containsExactly(first, third, second);
        assertThat(ids("sort=YEAR_DESC")).containsExactly(second, first, third);
    }

    @Test
    void equalPricesDoNotRepeatBetweenPages() throws Exception {
        List<Long> all = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            all.add(lot("Golf", 2018, "HAIL", BRNO, "500"));
        }

        for (String sort : List.of("PRICE_ASC", "PRICE_DESC", "YEAR_DESC")) {
            List<Long> seen = new ArrayList<>();
            for (int page = 0; page < 3; page++) {
                List<Long> ids = ids("size=2&sort=" + sort + "&page=" + page);
                assertThat(ids).hasSize(page < 2 ? 2 : 1).isSortedAccordingTo((a, b) -> Long.compare(b, a));
                seen.addAll(ids);
            }
            assertThat(seen).containsExactlyElementsOf(all.reversed());
        }
        mockMvc.perform(get("/api/lots?size=2&page=1&make=" + make))
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.size").value(2))
            .andExpect(jsonPath("$.total").value(5));
    }

    @Test
    void invalidParametersAreRejected() throws Exception {
        for (String query : List.of("yearFrom=abc", "size=61", "size=0", "page=-1", "sort=RANDOM", "status=FLYING", "damage=KRAKEN", "priceFrom=cheap")) {
            mockMvc.perform(get("/api/lots?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void detailsShowWholeVehicle() throws Exception {
        long id = lot("Golf", 2019, "FRONT_END", BRNO, "500");

        details(id)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.status").value("LISTED"))
            .andExpect(jsonPath("$.price").value(500.0))
            .andExpect(jsonPath("$.currentBid").value(nullValue()))
            .andExpect(jsonPath("$.vehicle.make").value(make))
            .andExpect(jsonPath("$.vehicle.titleType").value("SALVAGE"))
            .andExpect(jsonPath("$.vehicle.hasKeys").value(true))
            .andExpect(jsonPath("$.vehicle.yard.city").value("Brno"));
    }

    @Test
    void detailsShowPhotosInOrder() throws Exception {
        long id = lot("Golf", 2019, "FRONT_END", BRNO, "500");
        long another = lot("Passat", 2020, "BURN", BRNO, "500");
        String front = addPhoto(id, 0);
        String back = addPhoto(id, 2);
        String side = addPhoto(id, 1);
        addPhoto(another, 0);

        details(id)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photos.length()").value(3))
            .andExpect(jsonPath("$.photos[0]").value("https://photos.zerotick.test/" + front))
            .andExpect(jsonPath("$.photos[1]").value("https://photos.zerotick.test/" + side))
            .andExpect(jsonPath("$.photos[2]").value("https://photos.zerotick.test/" + back));
    }

    @Test
    void cardsShowTheFirstPhoto() throws Exception {
        long withPhotos = lot("Golf", 2019, "FRONT_END", BRNO, "500");
        long withoutPhotos = lot("Passat", 2020, "BURN", BRNO, "500");
        long withOnePhoto = lot("Polo", 2021, "SIDE", BRNO, "500");
        addPhoto(withPhotos, 1);
        String cover = addPhoto(withPhotos, 0);
        String another = addPhoto(withOnePhoto, 0);

        mockMvc.perform(get("/api/lots?make=" + make))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(3))
            .andExpect(jsonPath("$.items[0].id").value(withOnePhoto))
            .andExpect(jsonPath("$.items[0].cover").value("https://photos.zerotick.test/" + another))
            .andExpect(jsonPath("$.items[1].id").value(withoutPhotos))
            .andExpect(jsonPath("$.items[1].cover").value(nullValue()))
            .andExpect(jsonPath("$.items[2].id").value(withPhotos))
            .andExpect(jsonPath("$.items[2].cover").value("https://photos.zerotick.test/" + cover));
    }

    @Test
    void cardsShowTheSmallPhotoAndTheGalleryTheFullOne() throws Exception {
        long id = lot("Golf", 2019, "FRONT_END", BRNO, "500");
        String full = addPhoto(id, 0);
        String small = addSmallPhoto(full);

        mockMvc.perform(get("/api/lots?make=" + make))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].cover").value("https://photos.zerotick.test/" + small));
        details(id)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photos[0]").value("https://photos.zerotick.test/" + full));
    }

    @Test
    void cardsShowWhoLeads() throws Exception {
        long led = lot("Golf", 2019, "FRONT_END", BRNO, "500");
        lot("Passat", 2020, "BURN", BRNO, "500");
        scheduleLane(led);
        leadLot(led);
        String leader = JsonPath.read(details(led).andReturn().getResponse().getContentAsString(), "$.leader");

        assertThat(leader).matches("Bidder #[0-9A-F]{6}");
        mockMvc.perform(get("/api/lots?make=" + make))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].leader").value(nullValue()))
            .andExpect(jsonPath("$.items[1].leader").value(leader));
    }

    @Test
    void lotWithoutPhotosHasEmptyList() throws Exception {
        details(lot("Golf", 2019, "FRONT_END", BRNO, "500"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photos").isArray())
            .andExpect(jsonPath("$.photos").isEmpty());
    }

    @Test
    void reservePriceIsNeverShown() throws Exception {
        long id = lot("Golf", 2019, "FRONT_END", BRNO, "500");
        details(id).andExpect(jsonPath("$.reserveMet").value(nullValue()));

        jdbc.update("update lots set reserve_price = 1234.56 where id = ?", id);
        details(id).andExpect(jsonPath("$.reserveMet").value(false));
        jdbc.update("update lots set current_bid = 1234.55 where id = ?", id);
        details(id).andExpect(jsonPath("$.reserveMet").value(false));

        String list = mockMvc.perform(get("/api/lots?make=" + make)).andReturn().getResponse().getContentAsString();
        String details = details(id).andReturn().getResponse().getContentAsString();
        assertThat(list + details).doesNotContain("reservePrice").doesNotContain("1234.56");

        jdbc.update("update lots set current_bid = 1234.56 where id = ?", id);
        details(id).andExpect(jsonPath("$.reserveMet").value(true));
    }

    @Test
    void moreLotsDoNotNeedMoreQueries() throws Exception {
        List<String> yards = List.of(BRATISLAVA, KOSICE, BRNO);
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        for (int i = 0; i < 9; i++) {
            addPhoto(lot("Golf", 2018, "HAIL", yards.get(i % 3), "500"), 0);
        }

        statistics.setStatisticsEnabled(true);
        statistics.clear();
        try {
            assertThat(ids("")).hasSize(9);
            assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(3);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private long lot(String model, int year, String damage, String yard, String startingBid) throws Exception {
        long vehicleId = createdId("/api/seller/vehicles", """
            {"vin": "%s", "make": "%s", "model": "%s", "year": %d, "odometerKm": 84000, "primaryDamage": "%s",
             "titleType": "SALVAGE", "hasKeys": true, "runAndDrive": false, "yardId": %d}
            """.formatted(uniqueVin(), make, model, year, damage, yardId(yard)));
        long lotId = createdId("/api/seller/lots", """
            {"vehicleId": %d, "startingBid": %s}
            """.formatted(vehicleId, startingBid));
        mockMvc.perform(as(seller, post("/api/seller/lots/{id}/publish", lotId))).andExpect(status().isOk());
        return lotId;
    }

    private long createdId(String path, String body) throws Exception {
        String response = mockMvc.perform(as(seller, json(post(path), body)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(response, "$.id").longValue();
    }

    private List<Long> ids(String query) throws Exception {
        String body = mockMvc.perform(get("/api/lots?make=" + make + "&" + query))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return readIds(body);
    }

    private List<String> makes() throws Exception {
        String body = mockMvc.perform(get("/api/lots/makes"))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$");
    }

    private static List<Long> readIds(String body) {
        return JsonPath.<List<Number>>read(body, "$.items[*].id").stream().map(Number::longValue).toList();
    }

    private ResultActions details(long id) throws Exception {
        return mockMvc.perform(get("/api/lots/{id}", id));
    }

    private void setStatus(long id, String status) {
        jdbc.update("update lots set status = ? where id = ?", status, id);
    }

    private long yardId(String name) {
        return jdbc.queryForObject("select id from yards where name = ?", Long.class, name);
    }
}
