package com.feepayment.repository;

import com.feepayment.model.FeeStructure;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class FeeStructureRepository {

    private final JdbcTemplate jdbc;
    private volatile Set<String> feeColumns;

    private final RowMapper<FeeStructure> rowMapper = (rs, rowNum) -> {
        FeeStructure fs = new FeeStructure();
        Long id = longOrNull(rs, "id");
        fs.setId(id != null ? id : longOrNull(rs, "fee_structure_id"));
        fs.setDepartment(rs.getString("department"));
        String category = stringOrNull(rs, "category");
        fs.setCategory(category != null ? category : stringOrNull(rs, "fee_type"));
        fs.setTuitionFee(decimalOrNull(rs, "tuition_fee"));
        fs.setDevelopmentFee(decimalOrNull(rs, "development_fee"));
        fs.setExamFee(decimalOrNull(rs, "exam_fee"));
        fs.setUniversityFee(decimalOrNull(rs, "university_fee"));
        fs.setLibraryFee(decimalOrNull(rs, "library_fee"));
        fs.setLaboratoryFee(decimalOrNull(rs, "laboratory_fee"));
        fs.setInsuranceFee(decimalOrNull(rs, "insurance_fee"));
        fs.setOtherFee(decimalOrNull(rs, "other_fee"));
        java.math.BigDecimal total = decimalOrNull(rs, "total_amount");
        fs.setTotalAmount(total != null ? total : decimalOrNull(rs, "amount"));
        fs.setAcademicYear(stringOrNull(rs, "academic_year"));
        fs.setStatus(stringOrNull(rs, "status"));
        fs.setBtechYear(stringOrNull(rs, "btech_year"));
        fs.setGender(stringOrNull(rs, "gender"));
        fs.setIncomeLimit(stringOrNull(rs, "income_limit"));
        fs.setQuota(stringOrNull(rs, "quota"));
        return fs;
    };

    private static String stringOrNull(ResultSet rs, String name) throws SQLException {
        try { return rs.getString(name); } catch (SQLException ignored) { return null; }
    }

    private static java.math.BigDecimal decimalOrNull(ResultSet rs, String name) throws SQLException {
        try { return rs.getBigDecimal(name); } catch (SQLException ignored) { return null; }
    }

    private static Long longOrNull(ResultSet rs, String name) throws SQLException {
        try { long value = rs.getLong(name); return rs.wasNull() ? null : value; }
        catch (SQLException ignored) { return null; }
    }

    private Set<String> columns() {
        Set<String> known = feeColumns;
        if (known == null) {
            synchronized (this) {
                known = feeColumns;
                if (known == null) {
                    known = jdbc.queryForList(
                            "SELECT column_name FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'fee_structures'",
                            String.class).stream()
                            .map(name -> name.toLowerCase(Locale.ROOT))
                            .collect(Collectors.toUnmodifiableSet());
                    feeColumns = known;
                }
            }
        }
        return known;
    }

    public List<FeeStructure> findAll() {
        return jdbc.query("SELECT * FROM fee_structures ORDER BY " + idColumn() + " ASC", rowMapper);
    }

    public Optional<FeeStructure> findById(Long id) {
        return jdbc.query("SELECT * FROM fee_structures WHERE " + idColumn() + " = ?", rowMapper, id).stream().findFirst();
    }

    public Optional<FeeStructure> findByDepartmentAndCategory(String department, String category) {
        String categoryColumn = columns().contains("category") ? "category" : columns().contains("fee_type") ? "fee_type" : null;
        String categoryClause = categoryColumn != null ? " AND " + categoryColumn + " = ?" : "";
        if (categoryClause.isEmpty()) {
            return jdbc.query("SELECT * FROM fee_structures WHERE department = ? AND status = 'ACTIVE' LIMIT 1", rowMapper, department).stream().findFirst();
        }
        return jdbc.query("SELECT * FROM fee_structures WHERE department = ?" + categoryClause + " AND status = 'ACTIVE' LIMIT 1",
                rowMapper, department, category).stream().findFirst();
    }

    public Optional<FeeStructure> findByDepartment(String department) {
        return jdbc.query("SELECT * FROM fee_structures WHERE department = ? AND status = 'ACTIVE' LIMIT 1", rowMapper, department).stream().findFirst();
    }

    public Optional<FeeStructure> findApplicableFeeStructure(String academicYear, String department, String btechYear, String caste, String gender, String incomeLimit, String quota) {
        Set<String> columns = columns();
        StringBuilder sql = new StringBuilder("SELECT * FROM fee_structures WHERE department = ?");
        List<Object> args = new ArrayList<>();
        args.add(department);
        if (columns.contains("status")) sql.append(" AND status = 'ACTIVE'");
        if (columns.contains("academic_year")) {
            sql.append(" AND academic_year = ?");
            args.add(academicYear);
        }
        if (columns.contains("category")) {
            sql.append(" AND category = ?");
            args.add(caste);
        }
        addOptionalFilter(sql, args, columns, "btech_year", btechYear);
        addOptionalFilter(sql, args, columns, "gender", gender);
        addOptionalFilter(sql, args, columns, "income_limit", incomeLimit);
        addOptionalFilter(sql, args, columns, "quota", quota);
        sql.append(" LIMIT 1");
        return jdbc.query(sql.toString(), rowMapper, args.toArray()).stream().findFirst();
    }

    private static void addOptionalFilter(StringBuilder sql, List<Object> args, Set<String> columns, String column, String value) {
        if (columns.contains(column) && value != null) {
            sql.append(" AND (").append(column).append(" IS NULL OR LOWER(COALESCE(").append(column).append("::text, '')) = LOWER(?))");
            args.add(value);
        }
    }

    public void save(FeeStructure fs) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("department", fs.getDepartment());
        values.put("category", fs.getCategory() != null ? fs.getCategory() : "OPEN");
        values.put("fee_type", fs.getCategory() != null ? fs.getCategory() : "Annual Tuition & Development Fee");
        values.put("tuition_fee", fs.getTuitionFee());
        values.put("development_fee", fs.getDevelopmentFee());
        values.put("exam_fee", fs.getExamFee());
        values.put("university_fee", fs.getUniversityFee());
        values.put("library_fee", fs.getLibraryFee());
        values.put("laboratory_fee", fs.getLaboratoryFee());
        values.put("insurance_fee", fs.getInsuranceFee());
        values.put("other_fee", fs.getOtherFee());
        values.put("total_amount", fs.getTotalAmount());
        values.put("amount", fs.getTotalAmount());
        values.put("academic_year", fs.getAcademicYear());
        values.put("status", fs.getStatus() != null ? fs.getStatus() : "ACTIVE");
        values.put("btech_year", fs.getBtechYear());
        values.put("gender", fs.getGender());
        values.put("income_limit", fs.getIncomeLimit());
        values.put("quota", fs.getQuota());

        Set<String> columns = columns();
        List<Map.Entry<String, Object>> supported = values.entrySet().stream()
                .filter(entry -> columns.contains(entry.getKey()))
                .toList();
        String names = supported.stream().map(Map.Entry::getKey).collect(Collectors.joining(", "));
        String placeholders = supported.stream().map(entry -> "?").collect(Collectors.joining(", "));
        Object[] params = supported.stream().map(Map.Entry::getValue).toArray();

        if (fs.getId() == null) {
            jdbc.update("INSERT INTO fee_structures (" + names + ") VALUES (" + placeholders + ")", params);
        } else {
            String assignments = supported.stream().map(entry -> entry.getKey() + " = ?").collect(Collectors.joining(", "));
            Object[] updateParams = java.util.Arrays.copyOf(params, params.length + 1);
            updateParams[params.length] = fs.getId();
            jdbc.update("UPDATE fee_structures SET " + assignments + " WHERE " + idColumn() + " = ?", updateParams);
        }
    }

    private String idColumn() {
        return columns().contains("id") ? "id" : "fee_structure_id";
    }

    public int count() {
        Integer c = jdbc.queryForObject("SELECT COUNT(*) FROM fee_structures", Integer.class);
        return c != null ? c : 0;
    }
}
