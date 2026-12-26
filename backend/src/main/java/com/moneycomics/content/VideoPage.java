package com.moneycomics.content;

import java.util.List;

public record VideoPage(List<Video> items, int total, int page, int size) {
}
