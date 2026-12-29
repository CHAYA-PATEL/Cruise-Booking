package com.goa.goa_cruise_booking.service;

import com.goa.goa_cruise_booking.dto.BookingResponse;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

/**
 * Generates a boarding-pass style PNG ticket image with a CONFIRMED stamp.
 */
@Service
public class TicketImageService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    public byte[] generateTicketPng(BookingResponse booking) {
        int width = 920;
        int height = 460;

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Outer background
            g.setColor(new Color(241, 245, 249));
            g.fillRect(0, 0, width, height);

            // Ticket card
            int pad = 20;
            int cardW = width - pad * 2;
            int cardH = height - pad * 2;
            Shape cardShape = new RoundRectangle2D.Double(pad, pad, cardW, cardH, 24, 24);
            g.setColor(Color.WHITE);
            g.fill(cardShape);
            g.setColor(new Color(203, 213, 225));
            g.setStroke(new BasicStroke(2f));
            g.draw(cardShape);

            // Header bar
            g.setClip(cardShape);
            g.setColor(new Color(15, 76, 129));
            g.fillRect(pad, pad, cardW, 74);
            g.setClip(null);

            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
            g.drawString("GOA CRUISE BOOKING", pad + 28, pad + 46);

            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
            g.setColor(new Color(186, 230, 253));
            g.drawString("BOARDING PASS", width - pad - 185, pad + 45);

            // Perforated stub divider
            int stubX = width - pad - 240;
            g.setColor(new Color(203, 213, 225));
            float[] dash = {8f, 6f};
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, dash, 0f));
            g.drawLine(stubX, pad + 74, stubX, height - pad);

            // Top & bottom notch circles on divider
            g.setColor(new Color(241, 245, 249));
            g.fillOval(stubX - 12, pad - 12, 24, 24);
            g.fillOval(stubX - 12, height - pad - 12, 24, 24);

            // Main ticket body (left side)
            int leftX = pad + 28;
            int y = pad + 112;

            drawField(g, "CRUISE", booking.cruiseName(), leftX, y, 22);
            y += 56;
            drawField(g, "BOARDING POINT", booking.departureLocation(), leftX, y, 16);
            y += 54;

            drawField(g, "DATE", booking.slotDate().format(DATE_FMT), leftX, y, 17);
            drawField(g, "DEPARTURE", booking.departureTime().format(TIME_FMT), leftX + 200, y, 17);
            drawField(g, "PASSENGERS", String.valueOf(booking.passengerCount()), leftX + 390, y, 17);
            y += 54;

            String passengerNames = booking.passengers() == null || booking.passengers().isEmpty()
                    ? (booking.customerName() != null ? booking.customerName() : "Guest")
                    : booking.passengers().stream()
                    .map(BookingResponse.PassengerSummary::fullName)
                    .collect(Collectors.joining(", "));
            if (passengerNames.length() > 48) {
                passengerNames = passengerNames.substring(0, 45) + "...";
            }
            drawField(g, "PASSENGER(S)", passengerNames, leftX, y, 15);
            y += 54;

            drawField(g, "TOTAL AMOUNT", "INR " + booking.totalAmount().toPlainString(), leftX, y, 17);

            // Footer note
            g.setFont(new Font(Font.SANS_SERIF, Font.ITALIC, 12));
            g.setColor(new Color(100, 116, 139));
            g.drawString("Please arrive 30 minutes before departure and show this pass at the jetty.", leftX, height - pad - 16);

            // Right stub details
            int rightX = stubX + 24;
            int ry = pad + 118;
            drawField(g, "TICKET NO", booking.ticketNumber() != null ? booking.ticketNumber() : "N/A", rightX, ry, 16);
            ry += 60;
            drawField(g, "BOOKING REF", booking.bookingReference(), rightX, ry, 16);
            ry += 60;
            drawField(g, "STATUS", booking.status().name(), rightX, ry, 16);

            // Draw rotated CONFIRMED stamp
            drawConfirmedStamp(g, stubX - 95, height - pad - 115);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "png", out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate ticket PNG", ex);
        } finally {
            g.dispose();
        }
    }

    private void drawField(Graphics2D g, String label, String value, int x, int y, int valueSize) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        g.setColor(new Color(100, 116, 139));
        g.drawString(label, x, y);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, valueSize));
        g.setColor(new Color(15, 23, 42));
        g.drawString(value != null ? value : "-", x, y + valueSize + 4);
    }

    private void drawConfirmedStamp(Graphics2D g, int centerX, int centerY) {
        AffineTransform original = g.getTransform();
        g.translate(centerX, centerY);
        g.rotate(Math.toRadians(-16));

        Color stampColor = new Color(21, 128, 61, 215);
        g.setColor(stampColor);

        // Outer double border
        g.setStroke(new BasicStroke(4f));
        g.drawRoundRect(-92, -32, 184, 64, 12, 12);
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(-86, -26, 172, 52, 8, 8);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 24));
        FontMetrics fm = g.getFontMetrics();
        String text = "CONFIRMED";
        int textW = fm.stringWidth(text);
        g.drawString(text, -textW / 2, 6);

        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 9));
        String sub = "GOA CRUISE VERIFIED";
        int subW = g.getFontMetrics().stringWidth(sub);
        g.drawString(sub, -subW / 2, 20);

        g.setTransform(original);
    }
}
