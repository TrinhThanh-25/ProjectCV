package com.trinhthanh.marketplace;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

/** Ticket 06 spike: MapStruct + Lombok compile under -Werror, Error Prone and NullAway on JDK 25. */
class MapStructToolchainTest {

    @Test
    @DisplayName("MapStruct maps a Lombok-generated source onto a record")
    void mapsLombokSourceOntoRecord() {
        // given
        ToolchainSampleMapper mapper = Mappers.getMapper(ToolchainSampleMapper.class);
        ToolchainSampleMapper.Source source = new ToolchainSampleMapper.Source("Ao thun", 3);

        // when
        ToolchainSampleMapper.Target target = mapper.toTarget(source);

        // then
        assertThat(target).isEqualTo(new ToolchainSampleMapper.Target("Ao thun", 3));
    }
}
