import logoUso from '../assets/logo-uso.png';

export default function UniversityLogo({ className = '' }) {
  return (
    <div className={`university-logo ${className}`}>
      <img
        src={logoUso}
        alt="Universidad de Sonsonate — USO. Scientiae et bonis artibus."
        width={1319}
        height={512}
      />
    </div>
  );
}
