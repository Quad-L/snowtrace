package io.github.quadl.snowtrace.player;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import io.github.quadl.snowtrace.condition.Gender;
import io.github.quadl.snowtrace.story.Position;

/** player と player_flag を読み書きする SQL（詳細設計 4.5）。 */
@Repository
public class PlayerRepository {

	private final JdbcClient jdbc;

	public PlayerRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** 1 周目、クリアなしで作り、DB が作った ID（gen_random_uuid）を返す。 */
	public UUID insert(PlayerName name, Gender gender, String locationKey, Position position) {
		return jdbc.sql("""
				insert into player (gender, name, current_loop, cleared_loop, location_key, x, y)
				values (:gender, :name, 1, 0, :location, :x, :y)
				returning player_id
				""")
				.param("gender", gender.dbValue())
				.param("name", name.value())
				.param("location", locationKey)
				.param("x", position.x())
				.param("y", position.y())
				.query(UUID.class)
				.single();
	}

	/** フラグも含めて、1 回の SQL で読む（フラグは array(...) で 1 列にまとめる）。 */
	public Optional<Player> find(UUID id) {
		return jdbc.sql("""
				select p.player_id, p.gender, p.name, p.current_loop, p.cleared_loop, p.location_key, p.x, p.y,
				       array(select f.flag_key from player_flag f where f.player_id = p.player_id) as flags
				from player p
				where p.player_id = :id
				""")
				.param("id", id)
				.query((rs, rowNum) -> toPlayer(rs))
				.optional();
	}

	/** 消す。いなければ何もしない。フラグは外部キー（on delete cascade）で一緒に消える。 */
	public void delete(UUID id) {
		jdbc.sql("delete from player where player_id = :id").param("id", id).update();
	}

	private static Player toPlayer(ResultSet rs) throws SQLException {
		String[] flags = (String[]) rs.getArray("flags").getArray();
		return new Player(
				rs.getObject("player_id", UUID.class),
				new PlayerName(rs.getString("name")),
				Gender.fromDbValue(rs.getString("gender")),
				rs.getInt("current_loop"),
				rs.getInt("cleared_loop"),
				rs.getString("location_key"),
				new Position(rs.getInt("x"), rs.getInt("y")),
				Set.of(flags));
	}

}
