package com.example.recria.dto;

import java.util.List;

/**
 * 企業の「選考状況」と「応募元」の選択肢。
 * 画面のピル（company/form-parts.html など）とバリデーション（@Pattern）で同じ値を使う。
 */
public final class CompanyOptions {
    public static final List<String> STATUSES = List.of("選考中", "内定", "お見送り", "辞退");
    public static final List<String> SOURCES = List.of("リクナビ", "マイナビ", "OfferBox", "その他");

    /** 選考状況：選択肢のどれか、または空。 */
    public static final String STATUS_PATTERN = "^(選考中|内定|お見送り|辞退)?$";
    /** 応募元：選択肢のどれか、または空。 */
    public static final String SOURCE_PATTERN = "^(リクナビ|マイナビ|OfferBox|その他)?$";

    private CompanyOptions() {
    }
}
