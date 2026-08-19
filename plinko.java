import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.swing.*;

public class plinko extends JPanel implements ActionListener, KeyListener {
    
    private static class Ball {
        double x, y;
        double vx, vy;
        Color color;

        public Ball(double x, double y) {
            this.x = x;
            this.y = y;
            this.vx = 0;
            this.vy = 0;
            // Generate a random bright color
            this.color = Color.getHSBColor((float) Math.random(), 0.85f, 0.9f);
        }
    }

    private final List<Ball> activeBalls = new CopyOnWriteArrayList<>();
    private final double BALL_RADIUS = 8;

    private int totalPoints = 0;
    private int multiplier = 1;
    private int upgradeCost = 50;
    private final int[] SLOT_VALUES = {10, 50, 100, 50, 10}; 
    private final int SLOT_COUNT = 5;
    private final int SLOT_WIDTH = 500 / SLOT_COUNT; 

    private long lastTime = System.nanoTime();
    private final double TARGET_FPS = 120;
    private final double OPTIMAL_TIME = 1000000000 / TARGET_FPS; 
    
    private final double GRAVITY = 0.012;         
    private final double BOUNCE_REDUCTION = 0.4; 

    private final List<Point> pegs = new ArrayList<>();
    private final int PEG_RADIUS = 5;

    private final javax.swing.Timer timer = new javax.swing.Timer(1, this);

    public plinko() {
        int rows = 6;
        int startY = 100;
        int rowSpacing = 40;
        int colSpacing = 40;

        for (int row = 0; row < rows; row++) {
            int pegsInRow = row + 3; 
            int rowWidth = (pegsInRow - 1) * colSpacing;
            int startX = (500 - rowWidth) / 2; 

            for (int col = 0; col < pegsInRow; col++) {
                int x = startX + (col * colSpacing);
                int y = startY + (row * rowSpacing);
                pegs.add(new Point(x, y));
            }
        }
        
        // Setup focus properties and register key listeners
        setFocusable(true);
        requestFocusInWindow();
        addKeyListener(this);
        timer.start();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2d.setColor(new Color(230, 230, 230));
        g2d.fillRect(0, 0, 500, 60);
        g2d.setColor(Color.GRAY);
        g2d.drawLine(0, 60, 500, 60);

        g2d.setColor(Color.BLACK);
        g2d.setFont(new Font("Arial", Font.BOLD, 20));
        g2d.drawString("SCORE: " + totalPoints, 15, 35);

        // Upgrade box remains UI element (Spacebar is used to buy it or drop balls)
        g2d.setColor(totalPoints >= upgradeCost ? Color.GREEN : Color.RED);
        g2d.fillRect(320, 15, 160, 30);
        g2d.setColor(Color.BLACK);
        g2d.drawRect(320, 15, 160, 30);
        g2d.setFont(new Font("Arial", Font.BOLD, 10));
        g2d.drawString("UPGRADE (U-Key Cost: " + upgradeCost + ") x" + (multiplier + 1), 325, 34);

        int floorY = 350;
        for (int i = 0; i < SLOT_COUNT; i++) {
            int slotX = i * SLOT_WIDTH;
            g2d.setColor(i % 2 == 0 ? new Color(245, 245, 245) : new Color(235, 235, 235));
            g2d.fillRect(slotX, floorY, SLOT_WIDTH, 50);
            g2d.setColor(Color.BLACK);
            g2d.drawRect(slotX, floorY, SLOT_WIDTH, 50);
            g2d.setColor(Color.BLACK);
            g2d.setFont(new Font("Arial", Font.BOLD, 12));
            String text = (SLOT_VALUES[i] * multiplier) + " pts";
            int textWidth = g2d.getFontMetrics().stringWidth(text);
            g2d.drawString(text, slotX + (SLOT_WIDTH - textWidth) / 2, floorY + 30);
        }

        g2d.setColor(Color.BLUE);
        for (Point peg : pegs) {
            g2d.fillOval(peg.x - PEG_RADIUS, peg.y - PEG_RADIUS, PEG_RADIUS * 2, PEG_RADIUS * 2);
        }

        // Render every active ball with its uniquely cycling random color instance
        for (Ball ball : activeBalls) {
            g2d.setColor(ball.color);
            g2d.fillOval((int)(ball.x - BALL_RADIUS), (int)(ball.y - BALL_RADIUS), (int)BALL_RADIUS * 2, (int)BALL_RADIUS * 2);
            g2d.setColor(Color.BLACK);
            g2d.drawOval((int)(ball.x - BALL_RADIUS), (int)(ball.y - BALL_RADIUS), (int)BALL_RADIUS * 2, (int)BALL_RADIUS * 2);
        }
        
        // Top instruction prompt
        g2d.setColor(Color.DARK_GRAY);
        g2d.setFont(new Font("Arial", Font.PLAIN, 11));
        g2d.drawString("Press [SPACE] to drop a ball. Press [U] to purchase upgrade.", 15, 53);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        long now = System.nanoTime();
        long updateLength = now - lastTime;
        lastTime = now;

        double delta = updateLength / OPTIMAL_TIME;
        if (delta > 3.0) delta = 3.0; 

        // 1. Update Physics and Peg Collisions
        for (Ball ball : activeBalls) {
            ball.vy += GRAVITY * delta;
            ball.x += ball.vx * delta;
            ball.y += ball.vy * delta;

            for (Point peg : pegs) {
                double dx = ball.x - peg.x;
                double dy = ball.y - peg.y;
                double distance = Math.sqrt(dx * dx + dy * dy);
                double minDistance = BALL_RADIUS + PEG_RADIUS;

                if (distance < minDistance) {
                    if (distance == 0) distance = 0.1; 
                    ball.x = peg.x + (dx / distance) * minDistance;
                    ball.y = peg.y + (dy / distance) * minDistance;

                    double randomNudge = (Math.random() - 0.5) * 1.5;
                    ball.vx = (-ball.vx + randomNudge) * BOUNCE_REDUCTION;
                    ball.vy = -ball.vy * BOUNCE_REDUCTION;
                }
            }
        }

        // 2. Ball-to-Ball Elastic Physics Collisions
        List<Ball> ballList = new ArrayList<>(activeBalls);
        for (int i = 0; i < ballList.size(); i++) {
            for (int j = i + 1; j < ballList.size(); j++) {
                Ball b1 = ballList.get(i);
                Ball b2 = ballList.get(j);

                double dx = b2.x - b1.x;
                double dy = b2.y - b1.y;
                double distance = Math.sqrt(dx * dx + dy * dy);
                double minDist = BALL_RADIUS * 2;

                if (distance < minDist) {
                    if (distance == 0) distance = 0.1;

                    // Push balls apart to completely prevent sticking overlap
                    double overlap = minDist - distance;
                    double nx = dx / distance;
                    double ny = dy / distance;

                    b1.x -= nx * overlap * 0.5;
                    b1.y -= ny * overlap * 0.5;
                    b2.x += nx * overlap * 0.5;
                    b2.y += ny * overlap * 0.5;

                    // Elastic impulse velocity vector math exchange
                    double kx = b1.vx - b2.vx;
                    double ky = b1.vy - b2.vy;
                    double p = nx * kx + ny * ky;

                    if (p > 0) { // Moving towards each other
                        b1.vx -= p * nx * BOUNCE_REDUCTION;
                        b1.vy -= p * ny * BOUNCE_REDUCTION;
                        b2.vx += p * nx * BOUNCE_REDUCTION;
                        b2.vy += p * ny * BOUNCE_REDUCTION;
                    }
                }
            }
        }

        // 3. Score Detection and Floor Boundaries
        for (Ball ball : activeBalls) {
            if (ball.y >= 350 - BALL_RADIUS) {
                int slotIndex = (int) (ball.x / SLOT_WIDTH);
                if (slotIndex < 0) slotIndex = 0;
                if (slotIndex >= SLOT_COUNT) slotIndex = SLOT_COUNT - 1;
                
                totalPoints += SLOT_VALUES[slotIndex] * multiplier;
                activeBalls.remove(ball);
            }
        }

        repaint();
    }

    @Override
    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_SPACE) {
            // Drop a randomized position ball from top when pressing spacebar
            double randomX = 200 + (Math.random() * 100); 
            activeBalls.add(new Ball(randomX, 40));
        } else if (e.getKeyCode() == KeyEvent.VK_U) {
            // Process updates using the U key link mapping
            if (totalPoints >= upgradeCost) {
                totalPoints -= upgradeCost;
                multiplier++;
                upgradeCost *= 2;
            }
        }
    }

    @Override public void keyReleased(KeyEvent e) {}
    @Override public void keyTyped(KeyEvent e) {}

    public static void main(String[] args) {
        try {
            System.setProperty("sun.java2d.opengl", "true");
        } catch (Exception e) {}

        JFrame frame = new JFrame("Java Swing Plinko");
        plinko panel = new plinko();
        
        panel.setPreferredSize(new Dimension(500, 400));
        frame.add(panel);
        
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.pack();
        frame.setLocationRelativeTo(null); 
        frame.setVisible(true);
    }
}