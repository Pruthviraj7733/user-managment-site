package com.nexora.service;

import java.util.*;
import java.util.stream.Collectors;

public final class Reports {
    private Reports() {}

    static String cell(Object input) {
        String text=Objects.toString(input,"").strip();
        if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0))>=0) text="'"+text;
        return "\""+text.replace("\"","\"\"")+"\"";
    }

    public static String csv(List<Map<String,Object>> rows) {
        if (rows.isEmpty()) return "No records\r\n";
        var keys=rows.getFirst().keySet();
        StringBuilder csv=new StringBuilder(String.join(",",keys)).append("\r\n");
        for (var row : rows) csv.append(keys.stream().map(k->cell(row.get(k)))
                .collect(Collectors.joining(","))).append("\r\n");
        return csv.toString();
    }
}
