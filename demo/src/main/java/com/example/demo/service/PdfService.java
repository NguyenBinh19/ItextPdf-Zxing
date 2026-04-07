package com.example.demo.service;

import com.google.zxing.*;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.datamatrix.DataMatrixWriter;

import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.*;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;
import com.itextpdf.layout.Canvas;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.VerticalAlignment;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.util.regex.*;

@Service
public class PdfService {

    public byte[] processPdf(InputStream inputStream) throws Exception {

        // 🔥 dùng temp file thay vì RAM
        File tempFile = File.createTempFile("output_", ".pdf");

        try (
                PdfReader reader = new PdfReader(inputStream);
                PdfWriter writer = new PdfWriter(tempFile);
                PdfDocument pdfDoc = new PdfDocument(reader, writer)
        ) {

            // ===== 1. Extract invoice =====
            String invoice = extractInvoice(pdfDoc);

            // ===== 2. Generate DataMatrix (1 lần duy nhất)
            byte[] barcodeBytes = generateDataMatrixBytes(invoice);

            // ===== 3. Reuse font (tối ưu)
            PdfFont font = PdfFontFactory.createFont();

            // ===== 4. Loop page =====
            int totalPages = pdfDoc.getNumberOfPages();

            for (int i = 1; i <= totalPages; i++) {

                PdfPage page = pdfDoc.getPage(i);

                float width = page.getPageSize().getWidth();
                float height = page.getPageSize().getHeight();

                Canvas canvas = new Canvas(page, page.getPageSize());

                // 🔹 WATERMARK
                canvas.setFont(font)
                        .setFontSize(12)
                        .setFontColor(ColorConstants.GRAY)
                        .showTextAligned(
                                new Paragraph("Customer"),
                                width - 20,
                                height - 20,
                                i,
                                TextAlignment.RIGHT,
                                VerticalAlignment.TOP,
                                0
                        );

                // 🔹 DATAMATRIX
                Image img = new Image(ImageDataFactory.create(barcodeBytes));
                img.setFixedPosition(i, width - 140, 20);
                img.scaleToFit(120, 120);

                canvas.add(img);
                canvas.close();
            }
        }

        // 🔥 đọc file sau khi xử lý xong
        byte[] result = Files.readAllBytes(tempFile.toPath());

        // cleanup
        tempFile.delete();

        return result;
    }

    // ==============================

    private String extractInvoice(PdfDocument pdfDoc) {

        Pattern pattern = Pattern.compile("Invoice Number:\\s*(\\S+)");

        int totalPages = pdfDoc.getNumberOfPages();

        for (int i = 1; i <= totalPages; i++) {

            String text = PdfTextExtractor.getTextFromPage(pdfDoc.getPage(i));
            Matcher matcher = pattern.matcher(text);

            if (matcher.find()) {
                return matcher.group(1);
            }
        }

        return "UNKNOWN";
    }

    private byte[] generateDataMatrixBytes(String text) throws Exception {

        int size = 120;

        BitMatrix matrix = new DataMatrixWriter()
                .encode(text, BarcodeFormat.DATA_MATRIX, size, size);

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);

        for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
                image.setRGB(x, y, matrix.get(x, y) ? 0x000000 : 0xFFFFFF);
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(image, "png", baos);

        return baos.toByteArray();
    }
}