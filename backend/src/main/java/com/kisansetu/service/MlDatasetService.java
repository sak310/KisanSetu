package com.kisansetu.service;

import com.kisansetu.dto.MlMarketFeatureDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.*;

/**
 * Prepares ML-ready feature rows from persisted official AGMARKNET / OGD warehouse tables
 * while preserving full traceability back to original source records and actual arrivals (null if absent).
 */
@Service
public class MlDatasetService {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<MlMarketFeatureDto> buildFeatures(
            String crop,
            String state,
            String district,
            String mandi,
            LocalDate fromDate,
            LocalDate toDate,
            int limit) {

        int safeLimit = Math.max(1, Math.min(2000, limit));
        String stdCrop = (crop != null && !crop.trim().isEmpty() && !"ALL".equalsIgnoreCase(crop.trim()))
                ? CropTaxonomyCatalog.standardizeCropName(crop.trim())
                : null;
        String cleanDist = (district != null && !district.trim().isEmpty() && !"ALL".equalsIgnoreCase(district.trim()))
                ? MarketRecordIngestionService.normalizeDistrict(district.trim())
                : null;

        StringBuilder sql = new StringBuilder(
                "SELECT h.record_id, h.source_record_id, h.source, h.imported_at, " +
                "c.standardized_name, c.crop_category, m.state_name, d.district_name, m.mandi_name, " +
                "h.variety, h.grade, h.arrival_date, h.min_price, h.max_price, h.modal_price, h.price_unit, " +
                "a.arrival_quantity, a.arrival_unit " +
                "FROM historical_market_prices h " +
                "INNER JOIN crop_master c ON h.crop_id = c.crop_id " +
                "INNER JOIN mandi_master m ON h.mandi_id = m.mandi_id " +
                "INNER JOIN district_master d ON m.district_id = d.district_id " +
                "LEFT JOIN historical_market_arrivals a " +
                "  ON a.crop_id = h.crop_id AND a.mandi_id = h.mandi_id AND a.arrival_date = h.arrival_date " +
                "WHERE 1=1 ");

        List<Object> params = new ArrayList<>();
        if (stdCrop != null) {
            sql.append(" AND LOWER(c.standardized_name) = LOWER(?) ");
            params.add(stdCrop);
        }
        if (state != null && !state.trim().isEmpty() && !"ALL".equalsIgnoreCase(state.trim())) {
            sql.append(" AND LOWER(m.state_name) = LOWER(?) ");
            params.add(state.trim());
        }
        if (cleanDist != null) {
            sql.append(" AND LOWER(d.district_name) = LOWER(?) ");
            params.add(cleanDist);
        }
        if (mandi != null && !mandi.trim().isEmpty() && !"ALL".equalsIgnoreCase(mandi.trim())) {
            sql.append(" AND LOWER(m.mandi_name) = LOWER(?) ");
            params.add(mandi.trim());
        }
        if (fromDate != null) {
            sql.append(" AND h.arrival_date >= ? ");
            params.add(Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append(" AND h.arrival_date <= ? ");
            params.add(Date.valueOf(toDate));
        }
        sql.append(" ORDER BY h.arrival_date DESC, h.record_id DESC LIMIT ? ");
        params.add(safeLimit);

        List<MlMarketFeatureDto> rows = jdbcTemplate.query(sql.toString(), params.toArray(), (rs, idx) -> {
            MlMarketFeatureDto f = new MlMarketFeatureDto();
            f.setRecordId(rs.getLong("record_id"));
            f.setSourceRecordId(rs.getString("source_record_id"));
            f.setDataSource(rs.getString("source"));
            Timestamp impTs = rs.getTimestamp("imported_at");
            if (impTs != null) f.setLastFetchedAt(impTs.toLocalDateTime());

            f.setCrop(rs.getString("standardized_name"));
            f.setCropCategory(rs.getString("crop_category"));
            f.setState(rs.getString("state_name"));
            f.setDistrict(rs.getString("district_name"));
            f.setMandi(rs.getString("mandi_name"));
            f.setVariety(rs.getString("variety"));
            f.setGrade(rs.getString("grade"));

            LocalDate dt = rs.getDate("arrival_date").toLocalDate();
            f.setArrivalDate(dt);
            double minP = rs.getDouble("min_price");
            double maxP = rs.getDouble("max_price");
            double modP = rs.getDouble("modal_price");
            f.setMinPrice(round2(minP));
            f.setMaxPrice(round2(maxP));
            f.setModalPrice(round2(modP));
            f.setPriceUnit(rs.getString("price_unit"));
            f.setPriceSpread(round2(maxP - minP));

            Object arrObj = rs.getObject("arrival_quantity");
            if (arrObj instanceof Number) {
                f.setArrivalQuantity(round2(((Number) arrObj).doubleValue()));
                f.setArrivalUnit(rs.getString("arrival_unit"));
            }

            int m = dt.getMonthValue();
            f.setYear(dt.getYear());
            f.setMonth(m);
            f.setDayOfYear(dt.getDayOfYear());
            f.setWeekOfYear(dt.get(WeekFields.ISO.weekOfWeekBasedYear()));
            f.setQuarter(((m - 1) / 3) + 1);
            f.setAgriculturalSeason(resolveAgriSeason(m));
            double angle = 2.0 * Math.PI * (m / 12.0);
            f.setMonthSin(round4(Math.sin(angle)));
            f.setMonthCos(round4(Math.cos(angle)));
            return f;
        });

        // Sort chronologically ASC before computing causal rolling & lag price features per (crop|mandi)
        rows.sort(Comparator.comparing(MlMarketFeatureDto::getArrivalDate)
                .thenComparing(MlMarketFeatureDto::getRecordId));
        Map<String, List<MlMarketFeatureDto>> byGroup = new HashMap<>();
        for (MlMarketFeatureDto r : rows) {
            byGroup.computeIfAbsent(r.getCrop() + "|" + r.getMandi(), k -> new ArrayList<>()).add(r);
        }
        for (List<MlMarketFeatureDto> group : byGroup.values()) {
            for (int i = 0; i < group.size(); i++) {
                MlMarketFeatureDto cur = group.get(i);
                LocalDate curDt = cur.getArrivalDate();
                Double lag7 = null;
                double sum7 = 0, sum30 = 0;
                int cnt7 = 0, cnt30 = 0;
                for (int j = i - 1; j >= 0; j--) {
                    MlMarketFeatureDto prev = group.get(j);
                    long daysDiff = java.time.temporal.ChronoUnit.DAYS.between(prev.getArrivalDate(), curDt);
                    if (daysDiff <= 0) continue;
                    if (daysDiff <= 7) {
                        sum7 += prev.getModalPrice();
                        cnt7++;
                    }
                    if (daysDiff <= 30) {
                        sum30 += prev.getModalPrice();
                        cnt30++;
                    }
                    if (lag7 == null && daysDiff >= 5) {
                        lag7 = prev.getModalPrice();
                    }
                    if (daysDiff > 30) break;
                }
                if (lag7 != null) cur.setLag7ModalPrice(round2(lag7));
                if (cnt7 > 0) cur.setMa7ModalPrice(round2(sum7 / cnt7));
                if (cnt30 > 0) cur.setMa30ModalPrice(round2(sum30 / cnt30));
            }
        }

        Collections.reverse(rows);
        return rows;
    }

    public String toCsv(List<MlMarketFeatureDto> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("record_id,source_record_id,data_source,last_fetched_at,crop,crop_category,state,district,mandi,variety,grade,arrival_date,min_price,max_price,modal_price,price_unit,price_spread,arrival_quantity,arrival_unit,year,month,day_of_year,week_of_year,quarter,agricultural_season,month_sin,month_cos,lag7_modal_price,ma7_modal_price,ma30_modal_price\n");
        for (MlMarketFeatureDto r : rows) {
            sb.append(r.getRecordId()).append(',')
              .append(csvEsc(r.getSourceRecordId())).append(',')
              .append(csvEsc(r.getDataSource())).append(',')
              .append(r.getLastFetchedAt() != null ? r.getLastFetchedAt() : "").append(',')
              .append(csvEsc(r.getCrop())).append(',')
              .append(csvEsc(r.getCropCategory())).append(',')
              .append(csvEsc(r.getState())).append(',')
              .append(csvEsc(r.getDistrict())).append(',')
              .append(csvEsc(r.getMandi())).append(',')
              .append(csvEsc(r.getVariety())).append(',')
              .append(csvEsc(r.getGrade())).append(',')
              .append(r.getArrivalDate()).append(',')
              .append(r.getMinPrice()).append(',')
              .append(r.getMaxPrice()).append(',')
              .append(r.getModalPrice()).append(',')
              .append(csvEsc(r.getPriceUnit())).append(',')
              .append(r.getPriceSpread()).append(',')
              .append(r.getArrivalQuantity() != null ? r.getArrivalQuantity() : "").append(',')
              .append(csvEsc(r.getArrivalUnit())).append(',')
              .append(r.getYear()).append(',')
              .append(r.getMonth()).append(',')
              .append(r.getDayOfYear()).append(',')
              .append(r.getWeekOfYear()).append(',')
              .append(r.getQuarter()).append(',')
              .append(csvEsc(r.getAgriculturalSeason())).append(',')
              .append(r.getMonthSin()).append(',')
              .append(r.getMonthCos()).append(',')
              .append(r.getLag7ModalPrice() != null ? r.getLag7ModalPrice() : "").append(',')
              .append(r.getMa7ModalPrice() != null ? r.getMa7ModalPrice() : "").append(',')
              .append(r.getMa30ModalPrice() != null ? r.getMa30ModalPrice() : "")
              .append('\n');
        }
        return sb.toString();
    }

    private String resolveAgriSeason(int month) {
        if (month >= 6 && month <= 10) return "Kharif";
        if (month >= 11 || month <= 2) return "Rabi";
        return "Summer";
    }

    private String csvEsc(String s) {
        if (s == null) return "";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private double round4(double v) { return Math.round(v * 10000.0) / 10000.0; }
}
