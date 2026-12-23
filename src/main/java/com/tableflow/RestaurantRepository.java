package com.tableflow;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class RestaurantRepository {
 private final JdbcTemplate jdbc;
 RestaurantRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
 public List<Map<String,Object>> rows(String sql,Object... args){return jdbc.queryForList(sql,args);}
 public Map<String,Object> one(String sql,Object... args){var a=rows(sql,args);return a.isEmpty()?null:a.getFirst();}
 public int exec(String sql,Object...args){return jdbc.update(sql,args);}
 public long id(String sql,Object...args){return jdbc.queryForObject(sql+" RETURNING id",Long.class,args);}
 // Single-restaurant write serialization, released automatically on commit/rollback.
 // This is a PostgreSQL transaction lock, shared across application instances.
 public void lockWrites(){jdbc.query("SELECT pg_advisory_xact_lock(7346122031)",rs->{});}
}
