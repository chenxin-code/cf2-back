package com.cf.service;

import com.cf.common.Md5Util;
import com.cf.common.SessionConst;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.security.SecureRandom;

/**
 * 图形验证码服务：生成 3 位数字的验证码图片，并把答案存进 Session。
 *
 * <p>流程：</p>
 * <ol>
 *   <li>前端用 &lt;img src="/api/captcha"&gt; 请求验证码图片</li>
 *   <li>后端随机生成 3 个数字，把“数字的 MD5”存到 session 的 verify 属性里（与老项目一致）</li>
 *   <li>把数字画成带干扰线、噪点的 PNG 图片返回给浏览器</li>
 *   <li>用户提交表单时，后端把用户输入的数字也做 MD5，和 session 里存的比较</li>
 * </ol>
 *
 * <p>用 Java 自带的 java.awt 绘图 + ImageIO 输出 PNG，不需要额外依赖。</p>
 */
@Service
public class CaptchaService {

    /** 图片宽高（像素） */
    private static final int WIDTH = 104;
    private static final int HEIGHT = 38;

    /**
     * 生成验证码图片并直接写入 HTTP 响应。
     *
     * @param session  当前用户的会话（答案会存进去）
     * @param response HTTP 响应（图片二进制会写到这里）
     */
    public void writeCaptcha(HttpSession session, HttpServletResponse response) throws IOException {
        SecureRandom random = new SecureRandom();

        // 1. 随机生成 3 位数字验证码（0~9），拼成字符串，例如 "042"
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            code.append(random.nextInt(10));
        }

        // 2. 把答案的 MD5 存进 Session（老项目存的是 md5($yzm)，两边规则保持一致）
        session.setAttribute(SessionConst.CAPTCHA, Md5Util.md5(code.toString()));

        // 3. 画出图片
        BufferedImage image = draw(code.toString());

        // 4. 设置“不要缓存”，避免浏览器一直用旧验证码
        response.setContentType("image/png");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        ImageIO.write(image, "png", response.getOutputStream());
    }

    /** 在内存图片上绘制背景、干扰元素和验证码数字 */
    private BufferedImage draw(String code) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        SecureRandom random = new SecureRandom();

        // 开启抗锯齿，让文字边缘更平滑
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // 背景：从上到下的淡蓝灰渐变
        GradientPaint bg = new GradientPaint(0, 0, new Color(238, 243, 255),
                WIDTH, HEIGHT, new Color(214, 226, 250));
        g.setPaint(bg);
        g.fillRect(0, 0, WIDTH, HEIGHT);

        // 干扰线：6 条随机颜色、随机方向的细线
        for (int i = 0; i < 6; i++) {
            g.setColor(new Color(120 + random.nextInt(100), 120 + random.nextInt(100), 150 + random.nextInt(90)));
            g.drawLine(random.nextInt(WIDTH), random.nextInt(HEIGHT),
                    random.nextInt(WIDTH), random.nextInt(HEIGHT));
        }

        // 噪点：40 个小圆点
        for (int i = 0; i < 40; i++) {
            g.setColor(new Color(140 + random.nextInt(90), 140 + random.nextInt(90), 160 + random.nextInt(80)));
            int x = random.nextInt(WIDTH);
            int y = random.nextInt(HEIGHT);
            g.fillOval(x, y, 2, 2);
        }

        // 逐个绘制数字：每个数字随机颜色、随机上下偏移、轻微旋转，增加机器识别难度
        g.setFont(new Font("Arial", Font.BOLD, 27));
        for (int i = 0; i < code.length(); i++) {
            int digit = code.charAt(i) - '0';
            // 深色系随机：保证在浅色背景上清晰可读
            g.setColor(new Color(20 + random.nextInt(90), 30 + random.nextInt(90), 70 + random.nextInt(110)));

            AffineTransform old = g.getTransform();          // 保存当前变换
            int x = 16 + i * 28;                              // 每个数字的水平位置
            int y = 27 + random.nextInt(4) - 2;               // 轻微上下浮动
            g.rotate((random.nextInt(21) - 10) * Math.PI / 180.0, x + 8, y - 8); // 旋转 -10° ~ 10°
            g.drawString(String.valueOf(digit), x, y);
            g.setTransform(old);                              // 恢复变换
        }
        g.dispose();
        return image;
    }
}
