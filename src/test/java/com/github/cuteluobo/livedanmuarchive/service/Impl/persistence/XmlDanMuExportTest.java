package com.github.cuteluobo.livedanmuarchive.service.Impl.persistence;

import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.File;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class XmlDanMuExportTest {
    @TempDir
    Path directory;

    @Test
    void exportsTimedCommentsAndEmptyRanges() throws Exception {
        File db = directory.resolve("sample.sqlite").toFile();
        LocalDateTime start = LocalDateTime.of(2025, 4, 10, 12, 0);
        long time = start.toInstant(OffsetDateTime.now().getOffset()).toEpochMilli() + 1250;
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + db);
             Statement sql = connection.createStatement()) {
            sql.execute("CREATE TABLE danmu_format (id, font_color, font_size, transition_type, popup_style)");
            sql.execute("INSERT INTO danmu_format VALUES (1, 65280, 24, 1, 0)");
            sql.execute("CREATE TABLE danmu_data (id, user_id, data, format, type, create_time INTEGER, create_time_text)");
            sql.execute("INSERT INTO danmu_data VALUES (1, 7, '你好 <&> 🐾', 1, 1, " + time + ", '')");
            sql.execute("INSERT INTO danmu_data VALUES (2, 7, '下' || char(1) || '一条', 1, 1, " + (time + 1000) + ", '')");
            sql.execute("INSERT INTO danmu_data VALUES (3, 8, '另一位', NULL, 1, " + (time + 2000) + ", '')");
        }
        Sqlite2XmlFileDanMuFormatExportServiceImpl service =
                new Sqlite2XmlFileDanMuFormatExportServiceImpl(List.of(db), "sample", directory.toFile());
        try {
            File file = service.formatExportBySelector(start, start.plusMinutes(1)).getData();
            Document xml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
            assertEquals("i", xml.getDocumentElement().getTagName());
            assertEquals(3, xml.getElementsByTagName("d").getLength());
            Element first = (Element) xml.getElementsByTagName("d").item(0);
            Element second = (Element) xml.getElementsByTagName("d").item(1);
            assertEquals("你好 <&> 🐾", first.getTextContent());
            assertEquals("下一条", second.getTextContent());
            String[] fields = first.getAttribute("p").split(",");
            assertEquals(1.25, Double.parseDouble(fields[0]));
            assertEquals("1", fields[1]);
            assertEquals("24", fields[2]);
            assertEquals("65280", fields[3]);
            assertEquals(time / 1000, Long.parseLong(fields[4]));
            assertEquals(fields[6], second.getAttribute("p").split(",")[6]);
            Element third = (Element) xml.getElementsByTagName("d").item(2);
            assertNotEquals(fields[6], third.getAttribute("p").split(",")[6]);
            assertEquals("16777215", third.getAttribute("p").split(",")[3]);

            File empty = service.formatExportBySelector(start.plusMinutes(2), start.plusMinutes(3)).getData();
            Document emptyXml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(empty);
            assertEquals(0, emptyXml.getElementsByTagName("d").getLength());
        } finally {
            service.getSqliteFileSessionFactoryList().forEach(factory ->
                    ((PooledDataSource) factory.getConfiguration().getEnvironment().getDataSource()).forceCloseAll());
        }
    }
}
