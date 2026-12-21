package com.petclinic;
public class H2Functions {
 public static String dateFormat(java.sql.Date d, String f) { return d.toString(); }
 public static String timeFormat(java.sql.Time t, String f) { return t.toString().substring(0, 5); }
}
