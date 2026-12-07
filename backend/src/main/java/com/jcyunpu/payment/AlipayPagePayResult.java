package com.jcyunpu.payment;

/**
 * 电脑网站支付下单结果 · 官方前置扫码（qr_pay_mode=4）+ 完整收银台兜底。
 *
 * @param payQrUrl 嵌入商户弹窗 iframe 的 GET 收银台 URL（仅展示支付宝二维码页）
 * @param payFormHtml 完整收银台 POST form（无法扫码时同页跳转兜底）
 */
public record AlipayPagePayResult(String payQrUrl, String payFormHtml) {}
