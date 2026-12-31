package com.github.cuteluobo.livedanmuarchive.service.Impl.persistence;

import com.github.cuteluobo.livedanmuarchive.dto.DanMuDataModelSelector;
import com.github.cuteluobo.livedanmuarchive.exception.ServiceException;
import com.github.cuteluobo.livedanmuarchive.model.DanMuDataModel;
import com.github.cuteluobo.livedanmuarchive.pojo.DanMuExportDataInfo;
import com.github.cuteluobo.livedanmuarchive.pojo.DanMuFormat;
import com.github.cuteluobo.livedanmuarchive.pojo.FormatDanMuData;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 导出播放器可读取的 B 站 XML 弹幕，保留原有 SQLite 存档。 */
public class Sqlite2XmlFileDanMuFormatExportServiceImpl extends Sqlite2FileDanMuFormatExportService {
    private final Map<String, String> senders = new HashMap<>();
    private long rowId;

    public Sqlite2XmlFileDanMuFormatExportServiceImpl(List<File> files, String liveName, File directory) throws ServiceException {
        super(files, liveName, directory, ".xml");
    }

    @Override
    protected File createFileAndWriteHead(File file) throws IOException {
        rowId = 0;
        Files.writeString(file.toPath(), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<i>\n", StandardOpenOption.CREATE_NEW);
        return file;
    }

    @Override
    protected DanMuExportDataInfo<File> writeDanMuData(long start, File file, DanMuDataModelSelector selector) throws IOException {
        DanMuExportDataInfo<File> info = super.writeDanMuData(start, file, selector);
        Files.writeString(file.toPath(), "</i>\n", StandardOpenOption.APPEND);
        return info;
    }

    @Override
    protected String conventDanMuData(long start, FormatDanMuData[] tracks, int dbIndex,
                                      List<DanMuDataModel> rows, float trackHeight, int trackNum) {
        StringBuilder xml = new StringBuilder();
        for (DanMuDataModel row : rows) {
            DanMuFormat format = getDanMuFormatIndexMap().get(dbIndex + "-" + row.getFormat());
            int size = format == null ? (int) NORMAL_FONT_SIZE : format.getFontSize();
            int color = format == null ? 0xffffff : format.getFontColor() & 0xffffff;
            // 同一个存档中的同一用户跨页、跨分 P 使用同一个临时编号。
            String sender = senders.computeIfAbsent(dbIndex + ":" + row.getUserId(),
                    key -> Integer.toHexString(senders.size() + 1));
            xml.append("<d p=\"").append((row.getCreateTime() - start) / 1000.0)
                    .append(",1,").append(size).append(',').append(color).append(',')
                    .append(row.getCreateTime() / 1000).append(",0,").append(sender)
                    .append(',').append(++rowId).append("\">");
            if (row.getData() != null) {
                appendText(xml, row.getData());
            }
            xml.append("</d>\n");
        }
        return xml.toString();
    }

    private static void appendText(StringBuilder xml, String text) {
        // XML 1.0 不接受部分控制字符和未配对的代理项。
        text.codePoints().forEach(c -> {
            if (c == '&') {
                xml.append("&amp;");
            } else if (c == '<') {
                xml.append("&lt;");
            } else if (c == '>') {
                xml.append("&gt;");
            } else if (c == '\t' || c == '\n' || c == '\r' || (c >= 0x20 && c <= 0xd7ff)
                    || (c >= 0xe000 && c <= 0xfffd) || c >= 0x10000) {
                xml.appendCodePoint(c);
            }
        });
    }
}
