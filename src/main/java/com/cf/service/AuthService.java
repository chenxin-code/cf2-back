package com.cf.service;

import com.cf.common.AdminUser;
import com.cf.common.BadWords;
import com.cf.common.BizException;
import com.cf.common.LoginUser;
import com.cf.common.Md5Util;
import com.cf.common.ParamUtil;
import com.cf.common.SessionConst;
import com.cf.common.TimeUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.servlet.http.HttpSession;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.cf.common.ParamUtil.map;

/**
 * 账号相关的业务逻辑：验证码校验、用户登录/注册/改密/头像、管理员登录。
 *
 * <p>Controller 只负责“接请求、调这里的方法、返回结果”，
 * 真正的规则判断和数据库读写都写在 Service 里。</p>
 */
@Service
public class AuthService {

    @Autowired
    private NamedParameterJdbcTemplate jdbc;

    /** 上传目录，来自 application.yml */
    @Value("${cf.upload-dir}")
    private String uploadDir;

    // =====================================================================
    // 一、验证码
    // =====================================================================

    /**
     * 校验用户输入的验证码是否正确（一次性使用：无论对错都会把答案从 session 删掉）。
     *
     * @param session    当前会话
     * @param yzm        用户输入的验证码
     * @param failMessage 校验失败时要抛出的提示语（各接口统一为 "验证码错误!"）
     */
    public void checkCaptcha(HttpSession session, String yzm, String failMessage) {
        Object expected = session.getAttribute(SessionConst.CAPTCHA);
        // 删除已用过的验证码，防止同一张验证码被重复使用（暴力试密码）
        session.removeAttribute(SessionConst.CAPTCHA);
        if (expected == null || yzm == null || !expected.equals(Md5Util.md5(yzm))) {
            throw new BizException(failMessage);
        }
    }

    // =====================================================================
    // 二、普通用户：登录 / 注销 / 当前登录信息
    // =====================================================================

    /**
     * 用户登录。
     *
     * @return 登录成功的用户信息（userid、username、head、qb 等）
     */
    public Map<String, Object> login(String username, String password, String yzm, HttpSession session) {
        // 1. 非空校验（保留了老项目对输入 "0" 的特殊处理）
        if (ParamUtil.isEmpty(username) || ParamUtil.isEmpty(password) || ParamUtil.isEmpty(yzm)) {
            if ("0".equals(username) || "0".equals(password) || "0".equals(yzm)) {
                throw new BizException("非法输入！");
            }
            throw new BizException("请输入完整的信息!");
        }
        // 2. 不能全是空格
        if (ParamUtil.isSpaceOnly(username) || ParamUtil.isSpaceOnly(password) || ParamUtil.isSpaceOnly(yzm)) {
            throw new BizException("登录信息不能为纯空格!");
        }
        // 3. 校验验证码
        checkCaptcha(session, yzm, "验证码错误!");

        // 4. 按用户名查用户
        List<Map<String, Object>> users = jdbc.queryForList(
                "SELECT * FROM cf2_user WHERE username = :username",
                map("username", username));
        if (users.isEmpty()) {
            throw new BizException("用户名或密码错误!");
        }
        Map<String, Object> user = users.get(0);

        // 5. 比较密码密文：md5(输入的明文 + LOGIN_KEY) 与数据库里存的是否一致
        String encrypted = Md5Util.encryptUserPassword(password);
        if (!encrypted.equals(user.get("password"))) {
            throw new BizException("用户名或密码错误!");
        }

        // 6. 检查是否被后台管理员禁止登录（loginroot：1 允许，0 禁止）
        Integer loginroot = ParamUtil.toInt(user.get("loginroot"));
        if (loginroot == null || loginroot != 1) {
            throw new BizException("对不起 该用户已被后台管理员设置为禁止登录");
        }

        // 7. 登录成功：把用户 ID 和用户名放进 session
        LoginUser loginUser = new LoginUser(ParamUtil.toInt(user.get("userid")), String.valueOf(user.get("username")));
        session.setAttribute(SessionConst.USER, loginUser);

        return me(session);
    }

    /** 注销当前用户：把 session 里的用户信息删掉 */
    public void logout(HttpSession session) {
        session.removeAttribute(SessionConst.USER);
    }

    /** 查询当前登录用户的最新信息（每次从数据库查，保证余额、头像等都是最新的） */
    public Map<String, Object> me(HttpSession session) {
        LoginUser loginUser = (LoginUser) session.getAttribute(SessionConst.USER);
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT userid, username, head, qb, cfdian, leijihuode_qb, dianzancount, loginroot, dianzanroot, chatroot "
                        + "FROM cf2_user WHERE userid = :userid",
                map("userid", loginUser.getUserid()));
        if (rows.isEmpty()) {
            throw new BizException("用户不存在，请重新登录");
        }
        return rows.get(0);
    }

    // =====================================================================
    // 三、普通用户：注册 / 检查用户名 / 修改密码
    // =====================================================================

    /**
     * 用户注册。
     *
     * <p>校验规则与提示语全部沿用老项目；校验通过后在一个事务里
     * 往 5 张表写入初始数据（用户、占卜、刮刮乐、生财宝箱、轮回抽奖）。</p>
     *
     * @return 成功提示语
     */
    @Transactional
    public String register(String username, String password1, String password2,
                           String yzm, HttpSession session) {
        // 1. 非空校验（输入 "0" 时给出和具体字段对应的老提示）
        if (ParamUtil.isEmpty(username) || ParamUtil.isEmpty(password1)
                || ParamUtil.isEmpty(password2) || ParamUtil.isEmpty(yzm)) {
            if ("0".equals(username)) {
                throw new BizException("用户名长度违规！");
            }
            if ("0".equals(password1) || "0".equals(password2)) {
                throw new BizException("密码长度不能低于6位");
            }
            if ("0".equals(yzm)) {
                throw new BizException("验证码错误!");
            }
            throw new BizException("注册信息无效 请重试");
        }
        // 2. 纯空格校验
        if (ParamUtil.isSpaceOnly(username) || ParamUtil.isSpaceOnly(password1)
                || ParamUtil.isSpaceOnly(password2) || ParamUtil.isSpaceOnly(yzm)) {
            throw new BizException("注册信息不能为纯空格!");
        }
        // 3. 验证码
        checkCaptcha(session, yzm, "验证码错误!");

        // 4. 长度校验
        if (password1.length() > 16 || password2.length() > 16) {
            throw new BizException("密码长度不能超过16位");
        }
        if (password1.length() < 6 || password2.length() < 6) {
            throw new BizException("密码长度不能低于6位");
        }
        if (username.length() > 40 || username.length() < 2) {
            throw new BizException("用户名长度违规！");
        }
        // 5. 用户名敏感词校验
        if (BadWords.containsUsernameBadWord(username)) {
            throw new BizException("用户名包含非法字符！");
        }
        // 6. 用户名是否已被注册
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM cf2_user WHERE username = :username",
                map("username", username), Long.class);
        if (count != null && count > 0) {
            throw new BizException("用户名已经存在!");
        }
        // 7. 两次密码是否一致
        if (!password1.equals(password2)) {
            throw new BizException("密码不一致 请重试");
        }

        // 8. 写入数据库（方法上有 @Transactional，下面任何一步失败都会整体回滚）
        String encrypted = Md5Util.encryptUserPassword(password1);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        // 带“自增主键回填”的插入要用 SqlParameterSource 传参
        MapSqlParameterSource insertParams = new MapSqlParameterSource()
                .addValue("username", username)
                .addValue("password", encrypted)
                .addValue("showpassword", password2)
                .addValue("registertime", TimeUtil.now());
        jdbc.update("INSERT INTO cf2_user (username, password, showpassword, registertime) "
                        + "VALUES (:username, :password, :showpassword, :registertime)",
                insertParams,
                keyHolder, new String[]{"userid"});
        // 拿到自增主键 userid（新注册用户的 ID）
        int userid = keyHolder.getKey().intValue();

        // 新用户需要同时拥有 4 张“个人数据表”的一行记录（仓库 cf2_depot 是按道具逐行存的，不需要预建）
        jdbc.update("INSERT INTO cf2_zhanbu (userid, username) VALUES (:userid, :username)",
                map("userid", userid, "username", username));
        jdbc.update("INSERT INTO cf2_guaguale (userid, username) VALUES (:userid, :username)",
                map("userid", userid, "username", username));
        jdbc.update("INSERT INTO cf2_shengcaibaoxiang (userid, username) VALUES (:userid, :username)",
                map("userid", userid, "username", username));
        jdbc.update("INSERT INTO cf2_lunhui (userid, username) VALUES (:userid, :username)",
                map("userid", userid, "username", username));

        return "注册成功! 请登录......";
    }

    /**
     * 注册页“检查用户名”按钮：判断用户名能否使用。
     *
     * @return { available: true/false, message: "提示文字" }
     */
    public Map<String, Object> checkUsername(String name) {
        String message;
        boolean available = false;

        if (ParamUtil.isEmpty(name) || "0".equals(name)) {
            // 空输入提示输入；输入 "0" 按长度不合法处理（与老项目一致）
            message = "0".equals(name) ? "用户名长度不合法" : "请输入用户名";
        } else if (ParamUtil.isSpaceOnly(name)) {
            message = "用户名不能为纯空格";
        } else if (name.length() > 40 || name.length() < 2) {
            message = "用户名长度不合法";
        } else if (BadWords.containsUsernameBadWord(name)) {
            message = "用户名包含非法字符";
        } else {
            Long count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM cf2_user WHERE username = :username",
                    map("username", name), Long.class);
            if (count != null && count > 0) {
                message = "用户名已存在";
            } else {
                available = true;
                message = "恭喜!可以使用该用户名";
            }
        }

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("available", available);
        result.put("message", message);
        return result;
    }

    /**
     * 修改密码。成功后会把当前用户从 session 里移除（强制重新登录）。
     *
     * @return 成功提示语
     */
    @Transactional
    public String updatePassword(String password0, String password1, String password2,
                                 String yzm, HttpSession session) {
        // 1. 非空校验
        if (ParamUtil.isEmpty(password0) || ParamUtil.isEmpty(password1)
                || ParamUtil.isEmpty(password2) || ParamUtil.isEmpty(yzm)) {
            throw new BizException("信息无效 请重试");
        }
        // 2. 纯空格校验
        if (ParamUtil.isSpaceOnly(password0) || ParamUtil.isSpaceOnly(password1)
                || ParamUtil.isSpaceOnly(password2) || ParamUtil.isSpaceOnly(yzm)) {
            throw new BizException("输入的信息不能为纯空格!");
        }
        // 3. 验证码
        checkCaptcha(session, yzm, "验证码错误!");

        // 4. 新密码长度校验
        if (password1.length() > 16 || password2.length() > 16) {
            throw new BizException("新密码长度不能超过16位");
        }
        if (password1.length() < 6 || password2.length() < 6) {
            throw new BizException("新密码长度不能低于6位");
        }

        LoginUser loginUser = (LoginUser) session.getAttribute(SessionConst.USER);
        // 5. 当前密码是否正确
        List<Map<String, Object>> users = jdbc.queryForList(
                "SELECT password FROM cf2_user WHERE userid = :userid",
                map("userid", loginUser.getUserid()));
        if (users.isEmpty()
                || !Md5Util.encryptUserPassword(password0).equals(users.get(0).get("password"))) {
            throw new BizException("当前密码错误!");
        }
        // 6. 两次新密码是否一致
        if (!password1.equals(password2)) {
            throw new BizException("新密码不一致 请重试");
        }
        // 7. 新密码不能和原密码相同
        if (password1.equals(password0)) {
            throw new BizException("新密码不能与原密码一致!");
        }

        // 8. 更新 password（密文）和 showpassword（明文，老表有这一列）
        jdbc.update("UPDATE cf2_user SET password = :password, showpassword = :showpassword WHERE userid = :userid",
                map("password", Md5Util.encryptUserPassword(password1),
                        "showpassword", password2,
                        "userid", loginUser.getUserid()));

        // 9. 改密成功：注销当前登录状态
        session.removeAttribute(SessionConst.USER);
        return "恭喜你! 修改密码成功 系统将自动注销该用户 请重新登录!";
    }

    // =====================================================================
    // 四、普通用户：上传头像
    // =====================================================================

    /**
     * 上传并更新头像：
     * 校验图片 → 裁剪缩放成 100×100 的 PNG → 保存到 upload/head/ → 更新数据库 → 删除旧头像。
     *
     * @param file    前端上传的文件（表单字段名 file）
     * @param session 当前会话
     * @return { head: "新的头像访问地址" }
     */
    public Map<String, Object> uploadAvatar(MultipartFile file, HttpSession session) {
        LoginUser loginUser = (LoginUser) session.getAttribute(SessionConst.USER);

        // 1. 基本校验
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的头像图片");
        }
        String original = file.getOriginalFilename();
        String ext = "";
        if (original != null && original.lastIndexOf('.') >= 0) {
            ext = original.substring(original.lastIndexOf('.') + 1).toLowerCase();
        }
        if (!Arrays.asList("jpg", "jpeg", "gif", "png").contains(ext)) {
            throw new BizException("头像只支持 jpg / gif / png 格式");
        }
        if (file.getSize() > 3L * 1024 * 1024) {
            throw new BizException("头像文件不能超过 3MB");
        }

        // 2. 用 ImageIO 真正把内容解码成图片，解码失败说明不是合法图片
        BufferedImage source;
        try {
            source = ImageIO.read(file.getInputStream());
        } catch (IOException e) {
            source = null;
        }
        if (source == null) {
            throw new BizException("非法图像文件");
        }

        // 3. 裁剪成正方形并缩放成 100×100 的缩略图
        BufferedImage thumb = makeSquareThumbnail(source, 100);

        // 4. 保存到 upload/head/ 目录
        File dir = new File(uploadDir, "head");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new BizException("服务器创建上传目录失败");
        }
        String filename = "thumb_" + loginUser.getUserid() + "_" + System.currentTimeMillis() + ".png";
        File dest = new File(dir, filename);
        try {
            ImageIO.write(thumb, "png", dest);
        } catch (IOException e) {
            throw new BizException("头像保存失败，请重试");
        }

        // 5. 删除旧头像文件（只删除保存在我们新上传目录里的头像，默认头像和老项目路径不碰）
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT head FROM cf2_user WHERE userid = :userid",
                map("userid", loginUser.getUserid()));
        String oldHead = rows.isEmpty() ? null : (String) rows.get(0).get("head");
        String prefix = "/api/files/head/";
        if (oldHead != null && oldHead.startsWith(prefix)) {
            String oldName = oldHead.substring(prefix.length());
            // 防止旧文件名里带有 ../ 之类的路径穿越
            if (!oldName.contains("/") && !oldName.contains("\\") && !oldName.contains("..")) {
                File oldFile = new File(dir, oldName);
                if (oldFile.exists()) {
                    oldFile.delete();
                }
            }
        }

        // 6. 更新数据库里的头像地址
        String newHead = prefix + filename;
        jdbc.update("UPDATE cf2_user SET head = :head WHERE userid = :userid",
                map("head", newHead, "userid", loginUser.getUserid()));

        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("head", newHead);
        return result;
    }

    /** 把任意尺寸的图片居中裁剪成正方形，再缩放成 size×size */
    private BufferedImage makeSquareThumbnail(BufferedImage source, int size) {
        int w = source.getWidth();
        int h = source.getHeight();
        int side = Math.min(w, h);           // 正方形的边长取宽高中的较小值
        int sx = (w - side) / 2;             // 居中裁剪的起点 x
        int sy = (h - side) / 2;             // 居中裁剪的起点 y

        BufferedImage thumb = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = thumb.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        // 把源图的 (sx, sy, side, side) 区域画到目标图的 (0, 0, size, size) 区域
        g.drawImage(source, 0, 0, size, size, sx, sy, sx + side, sy + side, null);
        g.dispose();
        return thumb;
    }

    // =====================================================================
    // 五、后台管理员：登录 / 注销 / 当前登录信息
    // =====================================================================

    /** 管理员登录 */
    public Map<String, Object> adminLogin(String managername, String password, String yzm, HttpSession session) {
        if (ParamUtil.isEmpty(managername) || ParamUtil.isEmpty(password) || ParamUtil.isEmpty(yzm)) {
            throw new BizException("请输入完整的信息!");
        }
        if (ParamUtil.isSpaceOnly(managername) || ParamUtil.isSpaceOnly(password) || ParamUtil.isSpaceOnly(yzm)) {
            throw new BizException("登录信息不能为纯空格!");
        }
        checkCaptcha(session, yzm, "验证码错误!");

        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM cf2_manager WHERE managername = :managername",
                map("managername", managername));
        if (rows.isEmpty()) {
            throw new BizException("管理员账号或密码错误!");
        }
        Map<String, Object> manager = rows.get(0);
        // 管理员密码规则：md5(md5(md5(LOGIN_KEY + 明文)))
        if (!Md5Util.encryptAdminPassword(password).equals(manager.get("password"))) {
            throw new BizException("管理员账号或密码错误!");
        }

        session.setAttribute(SessionConst.ADMIN,
                new AdminUser(ParamUtil.toInt(manager.get("managerid")), String.valueOf(manager.get("managername"))));
        return adminMe(session);
    }

    /** 管理员注销 */
    public void adminLogout(HttpSession session) {
        session.removeAttribute(SessionConst.ADMIN);
    }

    /** 当前登录管理员的信息 */
    public Map<String, Object> adminMe(HttpSession session) {
        AdminUser admin = (AdminUser) session.getAttribute(SessionConst.ADMIN);
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("managerid", admin.getManagerid());
        result.put("managername", admin.getManagername());
        return result;
    }
}
