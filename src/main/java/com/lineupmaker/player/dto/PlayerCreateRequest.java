package com.lineupmaker.player.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PlayerCreateRequest {
    private String name;
    private String position;
    /** 정규 선수는 필수(1~99). 용병은 보내지 않는다. */
    private Integer backNumber;
    /** true면 용병으로 추가한다. 보내지 않으면 정규 선수. */
    private Boolean guest;
}
