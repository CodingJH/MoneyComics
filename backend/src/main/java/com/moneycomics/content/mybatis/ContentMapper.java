package com.moneycomics.content.mybatis;

import java.util.List;

import com.moneycomics.content.Channel;
import com.moneycomics.content.Program;
import com.moneycomics.content.Video;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/ContentMapper.xml에 있다. */
@Mapper
interface ContentMapper {

	Channel findChannel();

	List<Program> findPrograms();

	List<Video> findVideos(@Param("q") String q, @Param("type") Video.Type type);

	int countChannels();

	void insertChannel(Channel channel);

	void insertProgram(@Param("program") Program program, @Param("sortOrder") int sortOrder);

	void insertVideo(Video video);
}
