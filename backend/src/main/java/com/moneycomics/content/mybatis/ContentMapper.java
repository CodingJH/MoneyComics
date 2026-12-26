package com.moneycomics.content.mybatis;

import java.time.LocalDate;
import java.util.List;

import com.moneycomics.content.Channel;
import com.moneycomics.content.Program;
import com.moneycomics.content.Video;
import com.moneycomics.content.VideoQuery;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL은 resources/mapper/ContentMapper.xml에 있다. */
@Mapper
interface ContentMapper {

	Channel findChannel();

	List<Program> findPrograms();

	List<Video> findVideos(@Param("query") VideoQuery query, @Param("offset") int offset);

	int countVideos(@Param("query") VideoQuery query);

	Video findVideo(@Param("youtubeId") String youtubeId);

	List<Video> findRelated(@Param("youtubeId") String youtubeId, @Param("limit") int limit);

	int countChannels();

	void insertChannel(Channel channel);

	void updateChannelStats(@Param("subscribers") String subscribers, @Param("videoCount") String videoCount,
			@Param("asOf") LocalDate asOf);

	void insertProgram(@Param("program") Program program, @Param("sortOrder") int sortOrder);

	int updateVideo(Video video);

	void insertVideo(Video video);

	void mergeProgramVideo(@Param("playlistId") String playlistId, @Param("youtubeId") String youtubeId);
}
