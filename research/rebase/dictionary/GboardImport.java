package com.zerokeyboard.ime.tools;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.util.*;
import java.util.zip.*;

/** Read only an explicitly selected Gboard export. No extraction, network or private app access. */
public final class GboardImport {
    private static final int LIMIT = 2 * 1024 * 1024, MAX_ROWS = 10000;
    public static final class Entry {
        public final String word, shortcut, languageTag;
        Entry(String w, String s, String l) { word=w; shortcut=s; languageTag=l; }
    }
    private static byte[] bounded(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192];
        for(int n;(n=in.read(buffer))!=-1;) {
            if(n==0)continue;
            if(n>max-out.size())throw new IOException("Dictionary size limit");
            out.write(buffer,0,n);
        }
        return out.toByteArray();
    }
    public static List<Entry> read(InputStream source) throws IOException {
        byte[] bytes=bounded(source,LIMIT);
        if(bytes.length>=4 && bytes[0]=='P' && bytes[1]=='K') {
            byte[] found=null; int entries=0, total=0;
            try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))) {
                for(ZipEntry entry;(entry=zip.getNextEntry())!=null;) {
                    if(++entries>32)throw new IOException("Too many archive entries");
                    byte[] data=bounded(zip,LIMIT-total); total+=data.length;
                    if(!entry.isDirectory() && entry.getName().equals("dictionary.txt")) {
                        if(found!=null)throw new IOException("Duplicate dictionary");
                        found=data;
                    }
                    zip.closeEntry();
                }
            }
            if(found==null)throw new IOException("No dictionary.txt");
            bytes=found;
        }
        String text=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        if(text.startsWith("\uFEFF"))text=text.substring(1);
        LinkedHashMap<String,Entry> unique=new LinkedHashMap<>();
        try(BufferedReader reader=new BufferedReader(new StringReader(text))) {
            String header=reader.readLine();
            if(header==null||!(header.trim().equals("# Gboard Dictionary version:1")||
                    header.trim().equals("# Gboard Dictionary version:2")))throw new IOException("Unsupported dictionary header");
            boolean v2=header.trim().endsWith(":2");
            int rows=0;
            for(String line;(line=reader.readLine())!=null;) {
                if(line.trim().isEmpty()||line.startsWith("#"))continue;
                if(++rows>MAX_ROWS)throw new IOException("Too many dictionary rows");
                String[] fields=line.split("\t",-1);
                if(fields.length!=(v2?4:3))throw new IOException("Unsupported dictionary row");
                String shortcut=fields[0].trim(),word=fields[1].trim(),tag=fields[2].trim();
                if(word.isEmpty()||word.length()>128||shortcut.length()>64||tag.length()>40||
                    word.codePoints().anyMatch(Character::isISOControl)||
                    shortcut.codePoints().anyMatch(Character::isISOControl))continue;
                Locale locale=Locale.forLanguageTag(tag.replace('_','-'));
                String lang=locale.getLanguage();
                if(!tag.isEmpty()&&!lang.equals("ar")&&!lang.equals("en"))continue;
                String normalized=tag.isEmpty()?"":locale.toLanguageTag();
                Entry e=new Entry(word,shortcut.isEmpty()?null:shortcut,normalized);
                unique.putIfAbsent(normalized+"\t"+word+"\t"+shortcut,e);
            }
        }
        return Collections.unmodifiableList(new ArrayList<>(unique.values()));
    }
}
