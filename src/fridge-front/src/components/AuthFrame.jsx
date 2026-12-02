// 로그인 계열 화면의 공통 틀.
// 왼쪽: 어두운 주방 벽 앞에 선 4도어 냉장고(위 두 칸은 냉장, 아래 두 칸은 냉동).
//       냉장실 문에 소비기한 라벨 테이프가 붙어 있다.
// 오른쪽: 로그인·회원가입 폼.
const DOOR_TAPES = [
    { text: 'D-3 우유', tone: 'soon', door: 'left', style: { top: '18%', left: '16%', '--tilt': '-5deg' } },
    { text: 'D-DAY 두부', tone: 'gone', door: 'right', style: { top: '34%', left: '30%', '--tilt': '4deg' } },
    { text: 'D-12 김치', tone: 'fresh', door: 'left', style: { top: '52%', left: '10%', '--tilt': '-2deg' } },
    { text: 'D-40 만두', tone: 'fresh', door: 'right', style: { top: '64%', left: '34%', '--tilt': '3deg' } },
];

function Tapes({ door }) {
    return DOOR_TAPES.filter((tape) => tape.door === door).map((tape) => (
        <span key={tape.text} className={`tape tape--${tape.tone} fridge__tape`} style={tape.style}>
      {tape.text}
    </span>
    ));
}

export default function AuthFrame({ title, lead, children }) {
    return (
        <div className="auth-frame">
            <div className="kitchen" aria-hidden="true">
                <div className="kitchen__brand">
                    <p className="kitchen__name">냉장고를 부탁해</p>
                    <p className="kitchen__tagline">같이 쓰는 냉장고의 소비기한 관리</p>
                </div>

                <div className="fridge">
                    <div className="fridge__upper">
                        <div className="fridge__door fridge__door--left">
                            <span className="fridge__handle fridge__handle--right" />
                            <Tapes door="left" />
                        </div>
                        <div className="fridge__door fridge__door--right">
                            <span className="fridge__handle fridge__handle--left" />
                            <span className="fridge__display">3°C</span>
                            <Tapes door="right" />
                        </div>
                    </div>
                    <div className="fridge__lower">
                        <div className="fridge__drawer">
                            <span className="fridge__bar" />
                        </div>
                        <div className="fridge__drawer">
                            <span className="fridge__bar" />
                        </div>
                    </div>
                </div>
                <div className="fridge__shadow" />
                <div className="kitchen__floor" />
            </div>

            <div className="auth">
                <h1 className="auth__title">{title}</h1>
                {lead && <p className="auth__lead">{lead}</p>}
                {children}
            </div>
        </div>
    );
}